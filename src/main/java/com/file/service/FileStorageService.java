package com.file.service;

import com.file.model.FileMetadata;
import com.file.model.ShareLink; // NEW
import com.file.model.User;
import com.file.repository.FileMetadataRepository;
import com.file.repository.ShareLinkRepository; // NEW
import com.file.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import jakarta.transaction.Transactional; // NEW

import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional; // NEW
import java.util.UUID;

@Service
public class FileStorageService {

    // --- NEW: Define Max Quota (100MB) ---
    public static final long MAX_QUOTA_PER_USER = 100 * 1024 * 1024; // 100 MB

    private final Path fileStorageLocation;
    private final FileMetadataRepository fileMetadataRepository;
    private final UserRepository userRepository;
    private final ShareLinkRepository shareLinkRepository; // NEW

    // MODIFIED: Constructor
    public FileStorageService(@Value("${file.upload-dir}") String uploadDir,
                              FileMetadataRepository fileMetadataRepository,
                              UserRepository userRepository,
                              ShareLinkRepository shareLinkRepository) { // NEW
        this.fileStorageLocation = Paths.get(uploadDir).toAbsolutePath().normalize();
        this.fileMetadataRepository = fileMetadataRepository;
        this.userRepository = userRepository;
        this.shareLinkRepository = shareLinkRepository; // NEW
    }

    public FileMetadata getMetadataByStoredFilename(String storedFilename, String username) {
        return fileMetadataRepository.findByStoredFileNameAndUser_Username(storedFilename, username)
                .orElse(null);
    }

    @PostConstruct
    public void init() {
        try {
            Files.createDirectories(this.fileStorageLocation);
        } catch (Exception ex) {
            throw new RuntimeException("Could not create the directory where the uploaded files will be stored.", ex);
        }
    }

    // --- MODIFIED: Added Quota Check and User Update ---
    @Transactional
    public void storeFile(MultipartFile file, String username) {
        try {
            if (file.isEmpty()) {
                throw new RuntimeException("Failed to store empty file.");
            }
            User user = userRepository.findByUsername(username)
                    .orElseThrow(() -> new UsernameNotFoundException("User not found"));

            // --- QUOTA CHECK ---
            long newSize = file.getSize();
            if (user.getTotalStorageUsed() + newSize > MAX_QUOTA_PER_USER) {
                throw new RuntimeException("Storage quota exceeded. Cannot upload file.");
            }

            String originalFileName = file.getOriginalFilename();
            String extension = originalFileName.substring(originalFileName.lastIndexOf("."));
            String storedFileName = UUID.randomUUID().toString() + extension;
            Path targetLocation = this.fileStorageLocation.resolve(storedFileName);
            Files.copy(file.getInputStream(), targetLocation, StandardCopyOption.REPLACE_EXISTING);
            FileMetadata metadata = new FileMetadata();
            metadata.setOriginalFileName(originalFileName);
            metadata.setStoredFileName(storedFileName);
            metadata.setContentType(file.getContentType());
            metadata.setSize(newSize); // Use the newSize
            metadata.setUploadTime(LocalDateTime.now());
            metadata.setUser(user);
            fileMetadataRepository.save(metadata);

            // --- UPDATE USER QUOTA ---
            user.setTotalStorageUsed(user.getTotalStorageUsed() + newSize);
            userRepository.save(user);

        } catch (IOException ex) {
            throw new RuntimeException("Could not store file. Please try again!", ex);
        }
    }

    public Resource loadFileAsResource(String storedFileName) {
        try {
            Path filePath = this.fileStorageLocation.resolve(storedFileName).normalize();
            Resource resource = new UrlResource(filePath.toUri());
            if (resource.exists()) {
                return resource;
            } else {
                throw new RuntimeException("File not found " + storedFileName);
            }
        } catch (MalformedURLException ex) {
            throw new RuntimeException("File not found " + storedFileName, ex);
        }
    }

    // --- MODIFIED: Added Quota Update ---
    @Transactional
    public void deleteFile(Long fileId, String username) {
        FileMetadata metadata = fileMetadataRepository.findById(fileId)
                .orElseThrow(() -> new RuntimeException("File not found"));
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
        if (!metadata.getUser().getId().equals(user.getId())) {
            throw new SecurityException("User does not have permission to delete this file");
        }
        try {
            Path filePath = this.fileStorageLocation.resolve(metadata.getStoredFileName()).normalize();
            Files.deleteIfExists(filePath);

            // --- NEW: Delete any existing share links ---
            shareLinkRepository.findByFileMetadata_Id(fileId).ifPresent(shareLinkRepository::delete);

            // --- UPDATE USER QUOTA ---
            long fileSize = metadata.getSize();
            user.setTotalStorageUsed(user.getTotalStorageUsed() - fileSize);
            userRepository.save(user);

            // Delete metadata *after* updating user
            fileMetadataRepository.delete(metadata);

        } catch (IOException ex) {
            throw new RuntimeException("Could not delete file", ex);
        }
    }

    public List<FileMetadata> getFilesForUser(String username, String fileType) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));

        if (fileType == null || fileType.isEmpty()) {
            return fileMetadataRepository.findByUser(user);
        }
        else if (fileType.equals("word")) {
            return fileMetadataRepository.findByUserAndContentTypeContaining(user, "word");
        }
        else if (fileType.equals("pdf")) {
            return fileMetadataRepository.findByUserAndContentTypeStartingWith(user, "application/pdf");
        }
        else if (fileType.equals("image")) {
            return fileMetadataRepository.findByUserAndContentTypeStartingWith(user, "image/");
        }
        else if (fileType.equals("video")) {
            return fileMetadataRepository.findByUserAndContentTypeStartingWith(user, "video/");
        }
        else {
            return fileMetadataRepository.findByUserAndContentTypeStartingWith(user, fileType);
        }
    }

    // --- NEW: For Share Links ---
    @Transactional
    public ShareLink createShareLink(Long fileId, String username) {
        FileMetadata metadata = fileMetadataRepository.findById(fileId)
                .orElseThrow(() -> new RuntimeException("File not found"));
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("User not found"));
        if (!metadata.getUser().getId().equals(user.getId())) {
            throw new SecurityException("User does not have permission to share this file");
        }

        // Check if a link already exists
        Optional<ShareLink> existingLink = shareLinkRepository.findByFileMetadata_Id(fileId);
        if (existingLink.isPresent()) {
            return existingLink.get();
        }

        ShareLink newLink = new ShareLink();
        newLink.setToken(UUID.randomUUID().toString()); // Un-guessable token
        newLink.setFileMetadata(metadata);
        newLink.setUser(user);
        newLink.setCreateTime(LocalDateTime.now());
        return shareLinkRepository.save(newLink);
    }

    // --- NEW: For Share Links ---
    public ShareLink getFileByShareToken(String token) {
        return shareLinkRepository.findByToken(token)
                .orElse(null);
    }
}