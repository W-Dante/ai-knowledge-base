package com.knowledgebase.service;

import com.knowledgebase.dto.Dtos;
import com.knowledgebase.entity.Tag;
import com.knowledgebase.entity.User;
import com.knowledgebase.repository.TagRepository;
import com.knowledgebase.repository.UserRepository;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class TagService {

    private final TagRepository tagRepository;
    private final UserRepository userRepository;

    public TagService(TagRepository tagRepository, UserRepository userRepository) {
        this.tagRepository = tagRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<Dtos.TagResponse> listTags() {
        User user = currentUser();
        return tagRepository.findByUser(user).stream()
                .map(t -> Dtos.TagResponse.builder()
                        .id(t.getId())
                        .name(t.getName())
                        .noteCount(t.getNotes().size())
                        .createdAt(t.getCreatedAt())
                        .build())
                .collect(Collectors.toList());
    }

    @Transactional
    public Dtos.TagResponse createTag(Dtos.CreateTagRequest request) {
        User user = currentUser();
        String name = request.getName().toLowerCase();
        if (tagRepository.existsByNameAndUser(name, user)) {
            throw new IllegalArgumentException("Tag already exists: " + name);
        }
        Tag tag = tagRepository.save(Tag.builder().name(name).user(user).build());
        return Dtos.TagResponse.builder()
                .id(tag.getId()).name(tag.getName()).noteCount(0).createdAt(tag.getCreatedAt())
                .build();
    }

    @Transactional
    public void deleteTag(Long id) {
        User user = currentUser();
        Tag tag = tagRepository.findById(id)
                .filter(t -> t.getUser().getId().equals(user.getId()))
                .orElseThrow(() -> new EntityNotFoundException("Tag not found: " + id));
        tagRepository.delete(tag);
    }

    private User currentUser() {
        String username = SecurityContextHolder.getContext().getAuthentication().getName();
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new EntityNotFoundException("User not found"));
    }
}