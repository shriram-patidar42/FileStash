package com.file.controller;

import com.file.model.ShareLink;
import com.file.service.FileStorageService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.Map;

@RestController
@RequestMapping("/api/files")
public class FileApiController {

    private final FileStorageService fileStorageService;

    public FileApiController(FileStorageService fileStorageService) {
        this.fileStorageService = fileStorageService;
    }

    @PostMapping("/{id}/share")
    public ResponseEntity<?> createShareLink(@PathVariable Long id, @AuthenticationPrincipal UserDetails userDetails) {
        if (userDetails == null) {
            return ResponseEntity.status(401).body("Not authenticated");
        }

        try {
            ShareLink link = fileStorageService.createShareLink(id, userDetails.getUsername());

            // Build the full URL (e.g., http://localhost:8080/share/token)
            String shareUrl = ServletUriComponentsBuilder.fromCurrentContextPath()
                    .path("/share/")
                    .path(link.getToken())
                    .toUriString();

            return ResponseEntity.ok(Map.of("shareUrl", shareUrl));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(Map.of("error", e.getMessage()));
        }
    }
}