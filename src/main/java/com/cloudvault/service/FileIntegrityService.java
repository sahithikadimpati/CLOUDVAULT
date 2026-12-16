package com.cloudvault.service;

import com.cloudvault.entity.FileMetadata;
import com.cloudvault.repository.FileMetadataRepository;

import org.springframework.stereotype.Service;

import java.io.IOException;
import java.security.NoSuchAlgorithmException;
import java.util.Map;
import java.util.Optional;

@Service
public class FileIntegrityService {

    private final FileMetadataRepository repository;

    private final FileStorageService storageService;

    public FileIntegrityService(
            FileMetadataRepository repository,
            FileStorageService storageService) {

        this.repository = repository;
        this.storageService = storageService;
    }

    public Map<String, Object> verifyFile(String storageId)
            throws IOException, NoSuchAlgorithmException {

        Optional<FileMetadata> optionalMetadata =
                repository.findByStorageId(storageId);

        if (optionalMetadata.isEmpty()) {

            return Map.of(
                    "status", "NOT_FOUND",
                    "message", "File metadata not found"
            );
        }

        FileMetadata metadata = optionalMetadata.get();

        if (!storageService.fileExists(storageId)) {

            return Map.of(
                    "status", "MISSING",
                    "message", "Stored cloud file is missing"
            );
        }

        String originalHash = metadata.getSha256Hash();

        String currentHash =
                storageService.calculateSHA256(storageId);

        boolean intact = originalHash != null
                && originalHash.equalsIgnoreCase(currentHash);

        return Map.of(
                "fileId", metadata.getId().toString(),
                "filename", metadata.getOriginalFilename(),
                "storageId", storageId,
                "integrityStatus", intact ? "VERIFIED" : "MODIFIED",
                "message", intact
                        ? "File integrity verified. No changes detected."
                        : "File integrity check failed. File may have been modified.",
                "originalSHA256", originalHash == null ? "" : originalHash,
                "currentSHA256", currentHash
        );
    }
}