package com.knowledgebase.controller;

import com.knowledgebase.dto.Dtos;
import com.knowledgebase.service.TagService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/tags")
@Tag(name = "Tags", description = "Manage note labels/categories")
@SecurityRequirement(name = "bearerAuth")
public class TagController {

    private final TagService tagService;

    public TagController(TagService tagService) {
        this.tagService = tagService;
    }

    @GetMapping
    @Operation(summary = "List all tags for the current user")
    public ResponseEntity<Dtos.ApiResponse<List<Dtos.TagResponse>>> list() {
        return ResponseEntity.ok(Dtos.ApiResponse.ok(tagService.listTags()));
    }

    @PostMapping
    @Operation(summary = "Create a new tag")
    public ResponseEntity<Dtos.ApiResponse<Dtos.TagResponse>> create(
            @Valid @RequestBody Dtos.CreateTagRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Dtos.ApiResponse.ok("Tag created", tagService.createTag(request)));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete a tag")
    public ResponseEntity<Dtos.ApiResponse<Void>> delete(@PathVariable Long id) {
        tagService.deleteTag(id);
        return ResponseEntity.ok(Dtos.ApiResponse.ok("Tag deleted", null));
    }
}