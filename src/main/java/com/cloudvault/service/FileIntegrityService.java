package com.cloudvault.service;

import com.cloudvault.entity.FileMetadata;
import com.cloudvault.repository.FileMetadataRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class FileIntegrityService {

    private static final Pattern SHA256_PATTERN =
            Pattern.compile("^[a-fA-F0-9]{64}$");

    private final FileMetadataRepository repository;
    private final FileStorageService storageService;

    public FileIntegrityService(
            FileMetadataRepository repository,
            FileStorageService storageService) {

        this.repository = repository;
        this.storageService = storageService;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> verifyFile(
            String storageId,
            UUID ownerId)
            throws IOException, NoSuchAlgorithmException {

        if (storageId == null || storageId.isBlank()) {
            throw new IllegalArgumentException(
                    "Storage ID is required"
            );
        }

        if (ownerId == null) {
            throw new IllegalArgumentException(
                    "User identification is required"
            );
        }

        FileMetadata metadata = repository
                .findByStorageIdAndOwner_Id(storageId, ownerId)
                .orElse(null);

        if (metadata == null) {
            return Map.of(
                    "status", "NOT_FOUND",
                    "message", "File metadata not found"
            );
        }

        if (!storageService.fileExists(storageId)) {
            return buildResult(
                    metadata,
                    storageId,
                    "MISSING",
                    "Stored cloud file is missing",
                    "",
                    ""
            );
        }

        String originalHash = metadata.getSha256Hash();

        if (originalHash == null
                || !SHA256_PATTERN.matcher(originalHash).matches()) {

            return buildResult(
                    metadata,
                    storageId,
                    "INVALID_METADATA",
                    "Original file checksum is missing or invalid",
                    originalHash == null ? "" : originalHash,
                    ""
            );
        }

        String currentHash =
                storageService.calculateSHA256(storageId);

        if (currentHash == null
                || !SHA256_PATTERN.matcher(currentHash).matches()) {

            return buildResult(
                    metadata,
                    storageId,
                    "VERIFICATION_ERROR",
                    "Could not obtain a valid checksum from cloud storage",
                    originalHash,
                    currentHash == null ? "" : currentHash
            );
        }

        boolean intact = MessageDigest.isEqual(
                HexFormat.of().parseHex(originalHash),
                HexFormat.of().parseHex(currentHash)
        );

        return buildResult(
                metadata,
                storageId,
                intact ? "VERIFIED" : "MODIFIED",
                intact
                        ? "File integrity verified. No changes detected."
                        : "File integrity check failed. File may have been modified.",
                originalHash,
                currentHash
        );
    }

    private Map<String, Object> buildResult(
            FileMetadata metadata,
            String storageId,
            String integrityStatus,
            String message,
            String originalHash,
            String currentHash) {

        Map<String, Object> result = new LinkedHashMap<>();

        result.put(
                "fileId",
                metadata.getId() == null
                        ? ""
                        : metadata.getId().toString()
        );

        result.put("filename", metadata.getOriginalFilename());
        result.put("storageId", storageId);
        result.put("integrityStatus", integrityStatus);
        result.put("message", message);
        result.put("originalSHA256", originalHash);
        result.put("currentSHA256", currentHash);

        return result;
    }
}