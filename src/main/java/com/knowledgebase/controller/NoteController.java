package com.knowledgebase.controller;

import com.knowledgebase.dto.Dtos;
import com.knowledgebase.service.NoteService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/notes")
@Tag(name = "Notes", description = "CRUD operations for personal notes")
@SecurityRequirement(name = "bearerAuth")
public class NoteController {

    private final NoteService noteService;

    public NoteController(NoteService noteService) {
        this.noteService = noteService;
    }

    @PostMapping
    @Operation(summary = "Create a new note")
    public ResponseEntity<Dtos.ApiResponse<Dtos.NoteResponse>> create(
            @Valid @RequestBody Dtos.CreateNoteRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Dtos.ApiResponse.ok("Note created", noteService.createNote(request)));
    }

    @GetMapping
    @Operation(summary = "List all notes (paginated)")
    public ResponseEntity<Dtos.ApiResponse<Page<Dtos.NoteResponse>>> list(
            @PageableDefault(size = 20, sort = "createdAt") Pageable pageable) {
        return ResponseEntity.ok(Dtos.ApiResponse.ok(noteService.listNotes(pageable)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a specific note by ID (includes linked notes)")
    public ResponseEntity<Dtos.ApiResponse<Dtos.NoteResponse>> get(@PathVariable Long id) {
        return ResponseEntity.ok(Dtos.ApiResponse.ok(noteService.getNote(id)));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update an existing note")
    public ResponseEntity<Dtos.ApiResponse<Dtos.NoteResponse>> update(
            @PathVariable Long id,
            @Valid @RequestBody Dtos.UpdateNoteRequest request) {
        return ResponseEntity.ok(Dtos.ApiResponse.ok("Note updated", noteService.updateNote(id, request)));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a note")
    public ResponseEntity<Dtos.ApiResponse<Void>> delete(@PathVariable Long id) {
        noteService.deleteNote(id);
        return ResponseEntity.ok(Dtos.ApiResponse.ok("Note deleted", null));
    }

    @GetMapping("/search")
    @Operation(summary = "Keyword search across note titles and content")
    public ResponseEntity<Dtos.ApiResponse<List<Dtos.SearchResult>>> keywordSearch(
            @RequestParam String q,
            @PageableDefault(size = 10) Pageable pageable) {
        return ResponseEntity.ok(Dtos.ApiResponse.ok(noteService.keywordSearch(q, pageable)));
    }

    @PostMapping("/search/semantic")
    @Operation(summary = "Semantic search using AI embeddings (meaning-based)")
    public ResponseEntity<Dtos.ApiResponse<List<Dtos.SearchResult>>> semanticSearch(
            @Valid @RequestBody Dtos.SemanticSearchRequest request) {
        return ResponseEntity.ok(Dtos.ApiResponse.ok(noteService.semanticSearch(request)));
    }

    @PostMapping("/ask")
    @Operation(summary = "Ask an AI question answered from your notes")
    public ResponseEntity<Dtos.ApiResponse<Dtos.AiAskResponse>> ask(
            @Valid @RequestBody Dtos.AiAskRequest request) {
        return ResponseEntity.ok(Dtos.ApiResponse.ok(noteService.ask(request)));
    }

    @GetMapping("/stats")
    @Operation(summary = "Get knowledge base statistics for the current user")
    public ResponseEntity<Dtos.ApiResponse<Dtos.StatsResponse>> stats() {
        return ResponseEntity.ok(Dtos.ApiResponse.ok(noteService.getStats()));
    }
}