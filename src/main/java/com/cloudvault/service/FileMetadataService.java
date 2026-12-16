package com.cloudvault.service;

import com.cloudvault.entity.FileMetadata;
import com.cloudvault.repository.FileMetadataRepository;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class FileMetadataService {

    private final FileMetadataRepository repository;

    public FileMetadataService(FileMetadataRepository repository) {
        this.repository = repository;
    }

    public FileMetadata saveNewVersion(
            String filename,
            String storageId,
            String contentType,
            Long fileSize,
            String sha256Hash) {

        List<FileMetadata> versions =
                repository.findVersionsByFilename(filename);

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

        return repository.save(metadata);
    }

    public List<FileMetadata> getAllFiles() {
        return repository.findAll(
                Sort.by(Sort.Direction.DESC, "uploadedAt")
        );
    }

    public List<FileMetadata> getFileVersions(String filename) {
        return repository.findVersionsByFilename(filename);
    }
}