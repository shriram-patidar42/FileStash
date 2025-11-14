package com.file.controller;

import com.file.model.FileMetadata;
import com.file.service.FileStorageService;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType; // <-- IMPORT THIS
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.util.List;

@Controller
public class FileController {

    private final FileStorageService fileStorageService;

    public FileController(FileStorageService fileStorageService) {
        this.fileStorageService = fileStorageService;
    }

    // This method is fine, no changes
    @GetMapping("/")
    public String listFiles(Model model, Principal principal, @RequestParam(required = false) String type) {
        String username = principal.getName();
        List<FileMetadata> files = fileStorageService.getFilesForUser(username, type);
        model.addAttribute("files", files);
        model.addAttribute("username", username);
        model.addAttribute("activeFilter", type);
        return "index";
    }

    // This method is fine, no changes
    @PostMapping("/upload")
    public String uploadFile(@RequestParam("file") MultipartFile file, Principal principal, RedirectAttributes redirectAttributes) {
        if (file.isEmpty()) {
            redirectAttributes.addFlashAttribute("message", "Please select a file to upload.");
            return "redirect:/";
        }

        try {
            fileStorageService.storeFile(file, principal.getName());
            redirectAttributes.addFlashAttribute("message", "You successfully uploaded " + file.getOriginalFilename() + "!");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("message", "Upload failed! " + e.getMessage());
        }

        return "redirect:/";
    }

    // --- THIS IS THE FIXED METHOD ---
    @GetMapping("/files/{filename:.+}")
    @ResponseBody
    public ResponseEntity<Resource> serveFile(@PathVariable String filename, Principal principal) {
        try {
            // 1. Get the file's metadata.
            //    This includes a security check to ensure the logged-in user owns this file.
            FileMetadata fileMeta = fileStorageService.getMetadataByStoredFilename(filename, principal.getName());
            if (fileMeta == null) {
                // This means the file doesn't exist OR the user doesn't own it.
                return ResponseEntity.notFound().build();
            }

            // 2. Load the actual file's data as a Resource
            Resource fileResource = fileStorageService.loadFileAsResource(filename);

            // 3. Build the correct response
            return ResponseEntity.ok()
                    // --- THE FIX ---
                    // This tells the browser "This is a JPEG image" or "This is a PDF"
                    .contentType(MediaType.parseMediaType(fileMeta.getContentType()))

                    // This is also improved: it uses the *original* name, not the stored name
                    .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + fileMeta.getOriginalFileName() + "\"")

                    .body(fileResource);

        } catch (Exception e) {
            // Handle file not found, etc.
            return ResponseEntity.notFound().build();
        }
    }

    // This method is fine, no changes
    @GetMapping("/delete/{id}")
    public String deleteFile(@PathVariable Long id, Principal principal, RedirectAttributes redirectAttributes) {
        try {
            fileStorageService.deleteFile(id, principal.getName());
            redirectAttributes.addFlashAttribute("message", "File deleted successfully.");
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("message", "Error: " + e.getMessage());
        }
        return "redirect:/";
    }
}