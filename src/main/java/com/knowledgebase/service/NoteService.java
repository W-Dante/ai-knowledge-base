package com.knowledgebase.service;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.knowledgebase.dto.Dtos;
import com.knowledgebase.entity.Note;
import com.knowledgebase.entity.Tag;
import com.knowledgebase.entity.User;
import com.knowledgebase.repository.NoteRepository;
import com.knowledgebase.repository.TagRepository;
import com.knowledgebase.repository.UserRepository;

import jakarta.persistence.EntityNotFoundException;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class NoteService {

    private final NoteRepository noteRepository;
    private final TagRepository tagRepository;
    private final UserRepository userRepository;
    private final OpenAiService openAiService;

    public NoteService(NoteRepository noteRepository,
                       TagRepository tagRepository,
                       UserRepository userRepository,
                       OpenAiService openAiService) {
        this.noteRepository = noteRepository;
        this.tagRepository = tagRepository;
        this.userRepository = userRepository;
        this.openAiService = openAiService;
    }

    // ─── CRUD ────────────────────────────────────────────────────────────────

    @Transactional
    public Dtos.NoteResponse createNote(Dtos.CreateNoteRequest request) {
        User user = currentUser();

        Note note = Note.builder()
                .title(request.getTitle())
                .content(request.getContent())
                .user(user)
                .build();

        if (request.getTags() != null) {
            note.setTags(resolveTags(request.getTags(), user));
        }

        note = noteRepository.save(note);
        log.debug("Created note id={} for user={}", note.getId(), user.getUsername());
        return toResponse(note);
    }

    @Transactional(readOnly = true)
    public Page<Dtos.NoteResponse> listNotes(Pageable pageable) {
        User user = currentUser();
        return noteRepository.findByUser(user, pageable).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public Dtos.NoteResponse getNote(Long id) {
        Note note = findNoteForCurrentUser(id);
        return toResponseWithLinks(note);
    }

    @Transactional
    public Dtos.NoteResponse updateNote(Long id, Dtos.UpdateNoteRequest request) {
        Note note = findNoteForCurrentUser(id);

        if (request.getTitle() != null) note.setTitle(request.getTitle());
        if (request.getContent() != null) {
            note.setContent(request.getContent());
            // Invalidate stale summary and embedding on content change
            note.setSummarized(false);
            note.setEmbeddingGenerated(false);
            note.setEmbeddingData(null);
        }
        if (request.getTags() != null) {
            note.setTags(resolveTags(request.getTags(), note.getUser()));
        }

        note = noteRepository.save(note);
        return toResponse(note);
    }

    @Transactional
    public void deleteNote(Long id) {
        Note note = findNoteForCurrentUser(id);
        noteRepository.delete(note);
        log.debug("Deleted note id={}", id);
    }

    // ─── Search ──────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public List<Dtos.SearchResult> keywordSearch(String keyword, Pageable pageable) {
        User user = currentUser();
        return noteRepository.searchByKeyword(user, keyword, pageable)
                .stream()
                .map(n -> Dtos.SearchResult.builder()
                        .noteId(n.getId())
                        .title(n.getTitle())
                        .contentSnippet(snippet(n.getContent(), keyword))
                        .score(1.0)
                        .matchType("keyword")
                        .build())
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<Dtos.SearchResult> semanticSearch(Dtos.SemanticSearchRequest request) {
        User user = currentUser();
        List<Note> candidates = noteRepository.findAllWithEmbeddings(user);
        if (candidates.isEmpty()) {
            return List.of();
        }

        float[] queryEmbedding = openAiService.getEmbedding(request.getQuery());

        return candidates.stream()
                .map(n -> {
                    float[] noteEmbedding = deserializeEmbedding(n.getEmbeddingData());
                    double similarity = cosineSimilarity(queryEmbedding, noteEmbedding);
                    return Dtos.SearchResult.builder()
                            .noteId(n.getId())
                            .title(n.getTitle())
                            .contentSnippet(snippet(n.getContent(), null))
                            .score(similarity)
                            .matchType("semantic")
                            .build();
                })
                .sorted((a, b) -> Double.compare(b.getScore(), a.getScore()))
                .limit(request.getTopK())
                .collect(Collectors.toList());
    }

    // ─── AI ──────────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public Dtos.AiAskResponse ask(Dtos.AiAskRequest request) {
        User user = currentUser();

        // Find top 5 semantically relevant notes for context
        List<Note> candidates = noteRepository.findAllWithEmbeddings(user);
        List<Long> noteIds = new ArrayList<>();

        if (!candidates.isEmpty()) {
            float[] queryEmbedding = openAiService.getEmbedding(request.getQuestion());
            noteIds = candidates.stream()
                    .sorted((a, b) -> {
                        double simA = cosineSimilarity(queryEmbedding, deserializeEmbedding(a.getEmbeddingData()));
                        double simB = cosineSimilarity(queryEmbedding, deserializeEmbedding(b.getEmbeddingData()));
                        return Double.compare(simB, simA); // descending
                    })
                    .limit(5)
                    .map(Note::getId)
                    .collect(Collectors.toList());
        }

        // Build context from note content
        StringBuilder context = new StringBuilder();
        for (Long noteId : noteIds) {
            noteRepository.findByIdAndUser(noteId, user).ifPresent(n -> {
                context.append("--- Note: ").append(n.getTitle()).append(" ---\n");
                if (n.getContent() != null) {
                    context.append(n.getContent()).append("\n\n");
                }
            });
        }

        String answer = openAiService.ask(request.getQuestion(), context.toString());
        return Dtos.AiAskResponse.builder().answer(answer).referencedNoteIds(noteIds).build();
    }

    // ─── Stats ───────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public Dtos.StatsResponse getStats() {
        User user = currentUser();
        long totalNotes = noteRepository.countByUser(user);
        long totalTags = tagRepository.findByUser(user).size();
        long withEmbeddings = noteRepository.findAllWithEmbeddings(user).size();

        // Count summarized notes and total links in a single pass
        List<Note> allNotes = noteRepository.findByUser(user, Pageable.unpaged()).getContent();
        long summarized = allNotes.stream().filter(Note::isSummarized).count();
        long totalLinks = allNotes.stream().mapToLong(n -> n.getLinkedNotes().size()).sum();

        return Dtos.StatsResponse.builder()
                .totalNotes(totalNotes)
                .totalTags(totalTags)
                .notesWithEmbeddings(withEmbeddings)
                .notesSummarized(summarized)
                .totalLinks(totalLinks)
                .build();
    }

    // ─── Scheduled helpers (called by scheduler) ──────────────────────────────

    /**
     * Generate embeddings for all notes that don't have one yet (across all users).
     */
    @Transactional
    public void generateMissingEmbeddings() {
        List<User> allUsers = userRepository.findAll();
        for (User user : allUsers) {
            List<Note> missing = noteRepository.findByUserAndEmbeddingGeneratedFalse(user);
            for (Note note : missing) {
                try {
                    String textToEmbed = note.getTitle() + "\n" + (note.getContent() != null ? note.getContent() : "");
                    float[] embedding = openAiService.getEmbedding(textToEmbed);
                    note.setEmbeddingData(serializeEmbedding(embedding));
                    note.setEmbeddingGenerated(true);
                    noteRepository.save(note);
                    log.debug("Generated embedding for note id={}", note.getId());
                } catch (Exception e) {
                    log.error("Failed to generate embedding for note id={}: {}", note.getId(), e.getMessage());
                }
            }
        }
    }

    /**
     * Auto-summarize long notes that haven't been summarized yet.
     */
    @Transactional
    public void summarizePendingNotes() {
        List<User> allUsers = userRepository.findAll();
        for (User user : allUsers) {
            List<Note> pending = noteRepository.findByUserAndSummarizedFalseAndContentIsNotNull(user);
            for (Note note : pending) {
                if (note.getContent() != null && note.getContent().length() > 200) {
                    try {
                        String summary = openAiService.summarise(note.getContent());
                        note.setSummary(summary);
                        note.setSummarized(true);
                        noteRepository.save(note);
                        log.debug("Summarised note id={}", note.getId());
                    } catch (Exception e) {
                        log.error("Failed to summarise note id={}: {}", note.getId(), e.getMessage());
                    }
                }
            }
        }
    }

    /**
     * Build auto-links between notes using cosine similarity threshold.
     */
    @Transactional
    public void buildAutoLinks(double threshold) {
        List<User> allUsers = userRepository.findAll();
        for (User user : allUsers) {
            List<Note> notes = noteRepository.findAllWithEmbeddings(user);
            for (int i = 0; i < notes.size(); i++) {
                Note source = notes.get(i);
                List<Note> newLinks = new ArrayList<>();
                for (int j = 0; j < notes.size(); j++) {
                    if (i == j) continue;
                    Note target = notes.get(j);
                    float[] ve1 = deserializeEmbedding(source.getEmbeddingData());
                    float[] ve2 = deserializeEmbedding(target.getEmbeddingData());
                    double sim = cosineSimilarity(ve1, ve2);
                    if (sim >= threshold) {
                        newLinks.add(target);
                    }
                }
                source.setLinkedNotes(newLinks);
                noteRepository.save(source);
            }
            log.info("Rebuilt auto-links for user={}", user.getUsername());
        }
    }

    // ─── Private helpers ──────────────────────────────────────────────────────

    private User currentUser() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new EntityNotFoundException("User not found: " + username));
    }

    private Note findNoteForCurrentUser(Long id) {
        User user = currentUser();
        return noteRepository.findByIdAndUser(id, user)
                .orElseThrow(() -> new EntityNotFoundException("Note not found: " + id));
    }

    private List<Tag> resolveTags(List<String> tagNames, User user) {
        List<Tag> result = new ArrayList<>();
        for (String name : tagNames) {
            Tag tag = tagRepository.findByNameAndUser(name.toLowerCase(), user)
                    .orElseGet(() -> tagRepository.save(
                            Tag.builder().name(name.toLowerCase()).user(user).build()));
            result.add(tag);
        }
        return result;
    }

    private Dtos.NoteResponse toResponse(Note note) {
        return Dtos.NoteResponse.builder()
                .id(note.getId())
                .title(note.getTitle())
                .content(note.getContent())
                .summary(note.getSummary())
                .embeddingGenerated(note.isEmbeddingGenerated())
                .tags(note.getTags().stream().map(Tag::getName).collect(Collectors.toList()))
                .createdAt(note.getCreatedAt())
                .updatedAt(note.getUpdatedAt())
                .build();
    }

    private Dtos.NoteResponse toResponseWithLinks(Note note) {
        List<Dtos.LinkedNoteDto> links = note.getLinkedNotes().stream()
                .map(linked -> Dtos.LinkedNoteDto.builder()
                        .id(linked.getId())
                        .title(linked.getTitle())
                        .similarity(0.0) // similarity is computed at link-build time, stored implicitly
                        .build())
                .collect(Collectors.toList());

        return Dtos.NoteResponse.builder()
                .id(note.getId())
                .title(note.getTitle())
                .content(note.getContent())
                .summary(note.getSummary())
                .embeddingGenerated(note.isEmbeddingGenerated())
                .tags(note.getTags().stream().map(Tag::getName).collect(Collectors.toList()))
                .linkedNotes(links)
                .createdAt(note.getCreatedAt())
                .updatedAt(note.getUpdatedAt())
                .build();
    }

    private String snippet(String content, String keyword) {
        if (content == null) return "";
        if (keyword == null) return content.substring(0, Math.min(150, content.length())) + "...";
        int idx = content.toLowerCase().indexOf(keyword.toLowerCase());
        if (idx == -1) return content.substring(0, Math.min(150, content.length())) + "...";
        int start = Math.max(0, idx - 50);
        int end = Math.min(content.length(), idx + keyword.length() + 50);
        return (start > 0 ? "..." : "") + content.substring(start, end) + (end < content.length() ? "..." : "");
    }

    // ─── Embedding serialization ──────────────────────────────────────────────

    public static String serializeEmbedding(float[] embedding) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < embedding.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(embedding[i]);
        }
        return sb.toString();
    }

    public static float[] deserializeEmbedding(String data) {
        if (data == null || data.isBlank()) return new float[0];
        String[] parts = data.split(",");
        float[] vec = new float[parts.length];
        for (int i = 0; i < parts.length; i++) {
            vec[i] = Float.parseFloat(parts[i]);
        }
        return vec;
    }

    public static double cosineSimilarity(float[] a, float[] b) {
        if (a.length == 0 || b.length == 0 || a.length != b.length) return 0.0;
        double dot = 0, normA = 0, normB = 0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            normA += a[i] * a[i];
            normB += b[i] * b[i];
        }
        if (normA == 0 || normB == 0) return 0.0;
        return dot / (Math.sqrt(normA) * Math.sqrt(normB));
    }
}