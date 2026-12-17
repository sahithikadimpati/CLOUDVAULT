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

    // Find a file only if it belongs to the specified user.
    Optional<FileMetadata> findByStorageIdAndOwner_Id(
            String storageId,
            UUID ownerId
    );

    // Retrieve all files belonging to one user.
    List<FileMetadata> findAllByOwner_IdOrderByUploadedAtDesc(
            UUID ownerId
    );

    // Retrieve versions belonging to one user.
    @Query("""
        SELECT f FROM FileMetadata f
        WHERE LOWER(f.originalFilename) = LOWER(:filename)
        AND f.owner.id = :ownerId
        ORDER BY COALESCE(f.versionNumber, 1) DESC,
                 f.uploadedAt DESC
    """)
    List<FileMetadata> findVersionsByFilenameAndOwnerId(
            @Param("filename") String filename,
            @Param("ownerId") UUID ownerId
    );

    // Legacy query retained for existing functionality.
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