package com.cloudvault.repository;

import com.cloudvault.entity.BackupMetadata;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface BackupMetadataRepository
        extends JpaRepository<BackupMetadata, UUID> {

    Optional<BackupMetadata> findByOriginalStorageId(
            String originalStorageId
    );
}