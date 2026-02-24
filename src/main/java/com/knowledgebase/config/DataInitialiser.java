package com.knowledgebase.config;

import com.knowledgebase.entity.Note;
import com.knowledgebase.entity.Tag;
import com.knowledgebase.entity.User;
import com.knowledgebase.repository.NoteRepository;
import com.knowledgebase.repository.TagRepository;
import com.knowledgebase.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

/**
 * Seeds demo data when running with the default (dev) profile.
 * Remove or exclude this in production.
 */
@Configuration
@Slf4j
public class DataInitialiser {

    @Bean
    @Profile({"!prod", "!test"})
    public CommandLineRunner seedData(UserRepository userRepo,
                                     NoteRepository noteRepo,
                                     TagRepository tagRepo,
                                     PasswordEncoder encoder) {
        return args -> {
            if (userRepo.count() > 0) {
                org.slf4j.LoggerFactory.getLogger(DataInitialiser.class).info("[Init] Database already seeded – skipping.");
                return;
            }

            // Create demo user
            User demo = userRepo.save(User.builder()
                    .username("demo")
                    .email("demo@example.com")
                    .password(encoder.encode("password123"))
                    .role(User.Role.USER)
                    .build());

            // Create tags
            Tag aiTag = tagRepo.save(Tag.builder().name("ai").user(demo).build());
            Tag javaTag = tagRepo.save(Tag.builder().name("java").user(demo).build());

            // Create sample notes
            noteRepo.save(Note.builder()
                    .title("Introduction to Embeddings")
                    .content("Text embeddings are numerical representations of text that capture semantic meaning. "
                           + "Similar concepts have vectors that are close together in high-dimensional space. "
                           + "OpenAI's text-embedding-3-small model produces 1536-dimensional vectors.")
                    .user(demo)
                    .tags(List.of(aiTag))
                    .build());

            noteRepo.save(Note.builder()
                    .title("Spring Boot Basics")
                    .content("Spring Boot is an opinionated framework that simplifies building production-ready "
                           + "Java applications. Key features: auto-configuration, embedded server (Tomcat), "
                           + "starter dependencies, and Actuator for monitoring.")
                    .user(demo)
                    .tags(List.of(javaTag))
                    .build());

            noteRepo.save(Note.builder()
                    .title("Vector Similarity Search")
                    .content("Cosine similarity measures the angle between two vectors. It is used in semantic "
                           + "search to rank documents by meaning rather than exact keyword match. "
                           + "pgvector adds native vector support to PostgreSQL.")
                    .user(demo)
                    .tags(List.of(aiTag))
                    .build());

            org.slf4j.LoggerFactory.getLogger(DataInitialiser.class).info("[Init] Demo data seeded. Login: demo / password123");
        };
    }
}