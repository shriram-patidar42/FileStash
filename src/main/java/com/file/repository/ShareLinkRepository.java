package com.file.repository;

import com.file.model.ShareLink;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface ShareLinkRepository extends JpaRepository<ShareLink, Long> {
    Optional<ShareLink> findByToken(String token);
    Optional<ShareLink> findByFileMetadata_Id(Long fileId);
}