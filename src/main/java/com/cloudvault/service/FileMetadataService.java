package com.cloudvault.service;

import com.cloudvault.entity.FileMetadata;
import com.cloudvault.entity.UserAccount;
import com.cloudvault.repository.FileMetadataRepository;
import com.cloudvault.repository.UserAccountRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

@Service
public class FileMetadataService {

    private final FileMetadataRepository repository;
    private final UserAccountRepository userRepository;

    public FileMetadataService(
            FileMetadataRepository repository,
            UserAccountRepository userRepository) {

        this.repository = repository;
        this.userRepository = userRepository;
    }

    @Transactional
    public FileMetadata saveNewVersion(
            String filename,
            String storageId,
            String contentType,
            Long fileSize,
            String sha256Hash,
            UserAccount owner) {

        Objects.requireNonNull(owner, "File owner is required");

        UUID ownerId = Objects.requireNonNull(
                owner.getId(),
                "File owner ID is required"
        );

        if (filename == null || filename.isBlank()) {
            throw new IllegalArgumentException("Filename is required");
        }

        if (storageId == null || storageId.isBlank()) {
            throw new IllegalArgumentException("Storage ID is required");
        }

        String normalizedFilename = filename.toLowerCase(Locale.ROOT);

        UserAccount lockedOwner = userRepository
                .findByIdForUpdate(ownerId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "File owner does not exist"
                ));

        List<FileMetadata> versions =
                repository.findVersionsByFilenameAndOwnerId(
                        normalizedFilename,
                        ownerId
                );

        int nextVersion = versions.isEmpty()
                ? 1
                : Math.addExact(
                versions.get(0).getVersionNumber(),
                1
        );

        FileMetadata metadata = new FileMetadata(
                filename,
                storageId,
                contentType,
                fileSize,
                sha256Hash,
                nextVersion
        );

        metadata.setOwner(lockedOwner);

        return repository.save(metadata);
    }

    @Transactional(readOnly = true)
    public List<FileMetadata> getAllFiles(UserAccount owner) {

        Objects.requireNonNull(owner, "File owner is required");

        return repository.findAllByOwner_IdOrderByUploadedAtDesc(
                owner.getId()
        );
    }

    @Transactional(readOnly = true)
    public List<FileMetadata> getFileVersions(
            String filename,
            UserAccount owner) {

        Objects.requireNonNull(owner, "File owner is required");

        return repository.findVersionsByFilenameAndOwnerId(
                filename.toLowerCase(Locale.ROOT),
                owner.getId()
        );
    }
}