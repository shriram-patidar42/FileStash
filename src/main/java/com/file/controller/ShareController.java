package com.file.controller;

import com.file.model.FileMetadata;
import com.file.model.ShareLink;
import com.file.service.FileStorageService;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.ResponseBody;

@Controller
public class ShareController {

    private final FileStorageService fileStorageService;

    public ShareController(FileStorageService fileStorageService) {
        this.fileStorageService = fileStorageService;
    }

    @GetMapping("/share/{token}")
    @ResponseBody
    public ResponseEntity<?> serveSharedFile(@PathVariable String token) {
        try {
            ShareLink link = fileStorageService.getFileByShareToken(token);
            if (link == null) {
                return ResponseEntity.status(404).body("Share link not found or expired.");
            }

            FileMetadata fileMeta = link.getFileMetadata();
            Resource fileResource = fileStorageService.loadFileAsResource(fileMeta.getStoredFileName());

            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType(fileMeta.getContentType()))
                    .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + fileMeta.getOriginalFileName() + "\"")
                    .body(fileResource);

        } catch (Exception e) {
            return ResponseEntity.status(500).body("Could not serve file.");
        }
    }
}