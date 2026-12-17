package com.cloudvault.service;

import com.cloudvault.entity.FileMetadata;
import com.cloudvault.entity.UserAccount;
import com.cloudvault.repository.FileMetadataRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

@Service
public class FileMetadataService {

    private final FileMetadataRepository repository;

    public FileMetadataService(FileMetadataRepository repository) {
        this.repository = repository;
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

        List<FileMetadata> versions =
                repository.findVersionsByFilenameAndOwnerId(
                        filename,
                        owner.getId()
                );

        int nextVersion = versions.isEmpty()
                ? 1
                : versions.get(0).getVersionNumber() + 1;

        FileMetadata metadata = new FileMetadata(
                filename,
                storageId,
                contentType,
                fileSize,
                sha256Hash,
                nextVersion
        );

        metadata.setOwner(owner);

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
                filename,
                owner.getId()
        );
    }
}