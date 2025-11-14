package com.file.repository;

import com.file.model.FileMetadata;
import com.file.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FileMetadataRepository extends JpaRepository<FileMetadata, Long> {

    // --- Methods for finding files for a user ---

    // Finds all files for a user (no filter)
    List<FileMetadata> findByUser(User user);

    // Finds files where the content type *starts with* a string (e.g., "image/", "video/")
    List<FileMetadata> findByUserAndContentTypeStartingWith(User user, String contentType);

    // *** NEW (FIXES "WORD" BUG) ***
    // Finds files where the content type *contains* a string (e.g., "word")
    List<FileMetadata> findByUserAndContentTypeContaining(User user, String contentType);


    // --- Methods for security and file management ---

    // This is the method you added (from FileRepository)
    // It's used to securely get a file for viewing
    Optional<FileMetadata> findByStoredFileNameAndUser_Username(String storedFileName, String username);
}