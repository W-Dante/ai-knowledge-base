package com.knowledgebase.service;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import lombok.Data;
import lombok.extern.slf4j.Slf4j;

/**
 * Thin client wrapping the OpenAI API.
 * <p>
 * If OPENAI_API_KEY is not set, embedding calls return random mock vectors
 * and summarization returns a stub, so the app stays functional for demos.
 */
@Service
@Slf4j
public class OpenAiService {

    private final WebClient webClient;
    private final String model;
    private final String embeddingModel;
    private final boolean isMockMode;

    public OpenAiService(
            @Value("${openai.api.key:sk-placeholder}") String apiKey,
            @Value("${openai.api.base-url:https://api.openai.com/v1}") String baseUrl,
            @Value("${openai.api.model:gpt-3.5-turbo}") String model,
            @Value("${openai.api.embedding-model:text-embedding-3-small}") String embeddingModel) {

        this.model = model;
        this.embeddingModel = embeddingModel;
        this.isMockMode = apiKey.startsWith("sk-placeholder") || apiKey.isBlank();

        this.webClient = WebClient.builder()
                .baseUrl(baseUrl)
                .defaultHeader("Authorization", "Bearer " + apiKey)
                .defaultHeader("Content-Type", "application/json")
                .build();

        if (isMockMode) {
            log.warn("OpenAI API key not set – running in MOCK mode (embeddings & summaries are stubs).");
        }
    }

    /**
     * Returns a float array representing the embedding for the given text.
     * Dimension: 1536 (text-embedding-3-small).
     */
    public float[] getEmbedding(String text) {
        if (isMockMode) {
            return mockEmbedding(text);
        }
        try {
            EmbeddingResponse response = webClient.post()
                    .uri("/embeddings")
                    .bodyValue(Map.of("model", embeddingModel, "input", text))
                    .retrieve()
                    .bodyToMono(EmbeddingResponse.class)
                    .block();

            if (response == null || response.getData().isEmpty()) {
                throw new RuntimeException("Empty embedding response from OpenAI");
            }
            List<Double> embedding = response.getData().get(0).getEmbedding();
            float[] result = new float[embedding.size()];
            for (int i = 0; i < embedding.size(); i++) {
                result[i] = embedding.get(i).floatValue();
            }
            return result;
        } catch (Exception e) {
            log.error("Error fetching embedding from OpenAI: {}", e.getMessage());
            return mockEmbedding(text);
        }
    }

    /**
     * Summarize a note's content using GPT.
     */
    public String summarise(String content) {
        if (content == null || content.isBlank()) {
            return "[No content to summarise]";
        }
        if (isMockMode) {
            return "[Mock summary] " + content.substring(0, Math.min(80, content.length())) + "...";
        }
        try {
            String prompt = "Summarise the following note in 2-3 concise sentences:\n\n" + content;
            ChatResponse response = webClient.post()
                    .uri("/chat/completions")
                    .bodyValue(Map.of(
                            "model", model,
                            "messages", List.of(Map.of("role", "user", "content", prompt)),
                            "max_tokens", 200
                    ))
                    .retrieve()
                    .bodyToMono(ChatResponse.class)
                    .block();

            if (response == null || response.getChoices().isEmpty()) {
                return "[Summary unavailable]";
            }
            return response.getChoices().get(0).getMessage().getContent();
        } catch (Exception e) {
            log.error("Error summarising with OpenAI: {}", e.getMessage());
            return "[Summary unavailable – API error]";
        }
    }

    /**
     * Ask the AI a free-form question given context notes.
     */
    public String ask(String question, String contextNotes) {
        if (isMockMode) {
            return "[Mock AI answer] Based on your notes: This is a stub response. " +
                   "Set OPENAI_API_KEY to enable real answers.";
        }
        try {
            String prompt = """
                    You are a helpful assistant with access to the user's personal knowledge base.
                    Answer the question using ONLY the provided context notes.
                    If the answer is not in the notes, say so clearly.

                    Context notes:
                    %s

                    Question: %s
                    """.formatted(contextNotes, question);

            ChatResponse response = webClient.post()
                    .uri("/chat/completions")
                    .bodyValue(Map.of(
                            "model", model,
                            "messages", List.of(Map.of("role", "user", "content", prompt)),
                            "max_tokens", 500
                    ))
                    .retrieve()
                    .bodyToMono(ChatResponse.class)
                    .block();

            if (response == null || response.getChoices().isEmpty()) {
                return "[Answer unavailable]";
            }
            return response.getChoices().get(0).getMessage().getContent();
        } catch (Exception e) {
            log.error("Error querying AI: {}", e.getMessage());
            return "[Answer unavailable – API error]";
        }
    }

    // ─── Mock helpers ────────────────────────────────────────────────────────

    /**
     * Deterministic mock: uses hashCode to seed a simple float array.
     * Notes with similar content will NOT have similar mock embeddings – purely for demo.
     */
    private float[] mockEmbedding(String text) {
        float[] vec = new float[1536];
        int seed = text.hashCode();
        for (int i = 0; i < vec.length; i++) {
            seed = seed * 1664525 + 1013904223;
            vec[i] = (seed & 0xFFFF) / 65535.0f * 2 - 1;
        }
        return normalise(vec);
    }

    public float[] normalise(float[] v) {
        double norm = 0;
        for (float x : v) norm += x * x;
        norm = Math.sqrt(norm);
        if (norm == 0) return v;
        float[] result = new float[v.length];
        for (int i = 0; i < v.length; i++) result[i] = (float) (v[i] / norm);
        return result;
    }

    // ─── Response POJOs ──────────────────────────────────────────────────────

    @Data
    public static class EmbeddingResponse {
        private List<EmbeddingData> data;
    }

    @Data
    public static class EmbeddingData {
        private List<Double> embedding;
    }

    @Data
    public static class ChatResponse {
        private List<Choice> choices;
    }

    @Data
    public static class Choice {
        private Message message;
    }

    @Data
    public static class Message {
        private String content;
    }
}