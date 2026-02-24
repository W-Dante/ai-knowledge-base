package com.knowledgebase.scheduler;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.knowledgebase.service.NoteService;

import lombok.extern.slf4j.Slf4j;

/**
 * Daily scheduled workflows:
 *  1. Generate embeddings for any note missing one.
 *  2. Summarize long notes that haven't been summarized yet.
 *  3. Rebuild semantic auto-links between notes.
 *
 * Cron expressions use: second minute hour day month weekday
 */
@Component
@Slf4j
public class DailyKnowledgeWorkflow {

    private static final double LINK_SIMILARITY_THRESHOLD = 0.80;

    private final NoteService noteService;

    public DailyKnowledgeWorkflow(NoteService noteService) {
        this.noteService = noteService;
    }

    /**
     * Step 1 – Generate embeddings every day at 01:00 AM.
     */
    @Scheduled(cron = "0 0 1 * * *")
    public void generateEmbeddings() {
        log.info("[Scheduler] Starting daily embedding generation...");
        try {
            noteService.generateMissingEmbeddings();
            log.info("[Scheduler] Embedding generation complete.");
        } catch (Exception e) {
            log.error("[Scheduler] Embedding generation failed: {}", e.getMessage());
        }
    }

    /**
     * Step 2 – Summarise notes every day at 01:30 AM.
     */
    @Scheduled(cron = "0 30 1 * * *")
    public void summariseNotes() {
        log.info("[Scheduler] Starting daily note summarisation...");
        try {
            noteService.summarizePendingNotes();
            log.info("[Scheduler] Summarisation complete.");
        } catch (Exception e) {
            log.error("[Scheduler] Summarisation failed: {}", e.getMessage());
        }
    }

    /**
     * Step 3 – Rebuild auto-links every day at 02:00 AM (after embeddings are fresh).
     */
    @Scheduled(cron = "0 0 2 * * *")
    public void buildAutoLinks() {
        log.info("[Scheduler] Starting daily auto-link build (threshold={})...", LINK_SIMILARITY_THRESHOLD);
        try {
            noteService.buildAutoLinks(LINK_SIMILARITY_THRESHOLD);
            log.info("[Scheduler] Auto-link build complete.");
        } catch (Exception e) {
            log.error("[Scheduler] Auto-link build failed: {}", e.getMessage());
        }
    }

    /**
     * Health-check ping – runs every hour to show the app is alive in logs.
     */
    @Scheduled(cron = "0 0 * * * *")
    public void heartbeat() {
        log.info("[Scheduler] Heartbeat – Knowledge Base service is running.");
    }
}