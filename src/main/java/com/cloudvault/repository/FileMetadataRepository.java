package com.cloudvault.repository;

import com.cloudvault.entity.FileMetadata;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface FileMetadataRepository
        extends JpaRepository<FileMetadata, UUID> {

    Optional<FileMetadata> findByStorageId(String storageId);

    @Query("""
        SELECT f FROM FileMetadata f
        WHERE LOWER(f.originalFilename) = LOWER(:filename)
        ORDER BY COALESCE(f.versionNumber, 1) DESC,
                 f.uploadedAt DESC
    """)
    List<FileMetadata> findVersionsByFilename(
            @Param("filename") String filename
    );
}