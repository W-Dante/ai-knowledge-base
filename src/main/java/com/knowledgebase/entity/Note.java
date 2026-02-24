package com.knowledgebase.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "notes")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Note {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String content;

    @Column(columnDefinition = "TEXT")
    private String summary;

    /**
     * Embedding stored as a serialized float array (comma-separated string).
     * In production with pgvector, use a native vector column instead.
     */
    @Column(columnDefinition = "TEXT")
    private String embeddingData;

    @Column(nullable = false)
    @Builder.Default
    private boolean embeddingGenerated = false;

    @Column(nullable = false)
    @Builder.Default
    private boolean summarized = false;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
        name = "note_tags",
        joinColumns = @JoinColumn(name = "note_id"),
        inverseJoinColumns = @JoinColumn(name = "tag_id")
    )
    @Builder.Default
    private List<Tag> tags = new ArrayList<>();

    /**
     * Related notes discovered via semantic similarity.
     */
    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
        name = "note_links",
        joinColumns = @JoinColumn(name = "source_note_id"),
        inverseJoinColumns = @JoinColumn(name = "linked_note_id")
    )
    @Builder.Default
    private List<Note> linkedNotes = new ArrayList<>();

    @CreationTimestamp
    @Column(updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    private LocalDateTime updatedAt;
}