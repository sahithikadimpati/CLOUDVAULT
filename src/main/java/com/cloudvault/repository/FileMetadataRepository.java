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

    Optional<FileMetadata> findByStorageIdAndOwner_Id(
            String storageId,
            UUID ownerId
    );

    List<FileMetadata> findAllByOwner_IdOrderByUploadedAtDesc(
            UUID ownerId
    );

    @Query("""
        SELECT f FROM FileMetadata f
        WHERE f.normalizedFilename = LOWER(:filename)
        AND f.owner.id = :ownerId
        ORDER BY f.versionNumber DESC, f.uploadedAt DESC
    """)
    List<FileMetadata> findVersionsByFilenameAndOwnerId(
            @Param("filename") String filename,
            @Param("ownerId") UUID ownerId
    );

    @Query("""
        SELECT f FROM FileMetadata f
        WHERE f.normalizedFilename = LOWER(:filename)
        ORDER BY f.versionNumber DESC, f.uploadedAt DESC
    """)
    List<FileMetadata> findVersionsByFilename(
            @Param("filename") String filename
    );
}