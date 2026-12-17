package com.cloudvault.service;

import com.cloudvault.entity.BackupMetadata;
import com.cloudvault.repository.BackupMetadataRepository;

import org.springframework.stereotype.Service;

import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;

@Service
public class BackupService {

    private final BackupMetadataRepository repository;

    private final FileStorageService storageService;

    private final B2ObjectStorageService cloudStorage;

    public BackupService(
            BackupMetadataRepository repository,
            FileStorageService storageService,
            B2ObjectStorageService cloudStorage) {

        this.repository = repository;
        this.storageService = storageService;
        this.cloudStorage = cloudStorage;
    }

    // CREATE CLOUD BACKUP

    // CREATE AND AUTOMATICALLY VERIFY CLOUD BACKUP

    public BackupMetadata createBackup(
            String originalStorageId,
            String sha256Hash) throws IOException {

        if (!storageService.fileExists(originalStorageId)) {
            throw new IOException("Original cloud file does not exist");
        }

        String backupId = originalStorageId;

        try {

            // Step 1: Upload backup
            cloudStorage.backupFile(originalStorageId);

            // Step 2: Confirm backup exists
            if (!cloudStorage.backupFileExists(backupId)) {
                throw new IllegalStateException(
                        "Backup upload failed: cloud backup not found"
                );
            }

            // Step 3: Download backup for verification
            byte[] backupContent =
                    cloudStorage.downloadBackupFile(backupId);

            // Step 4: Calculate backup SHA-256
            String backupHash;

            try {
                backupHash = calculateHash(backupContent);
            } catch (NoSuchAlgorithmException exception) {
                throw new IllegalStateException(
                        "SHA-256 algorithm unavailable",
                        exception
                );
            }

            // Step 5: Compare original and backup hashes
            if (!backupHash.equalsIgnoreCase(sha256Hash)) {
                throw new IllegalStateException(
                        "Backup integrity verification failed"
                );
            }

            // Step 6: Save metadata only after successful verification
            BackupMetadata metadata = new BackupMetadata(
                    originalStorageId,
                    backupId,
                    sha256Hash
            );

            return repository.save(metadata);

        } catch (RuntimeException exception) {

            // Clean up failed backup
            try {
                cloudStorage.deleteBackup(backupId);
            } catch (RuntimeException cleanupException) {
                exception.addSuppressed(cleanupException);
            }

            throw exception;
        }
    }

    // GET BACKUP DETAILS

    public Map<String, Object> getBackupDetails(
            String originalStorageId) {

        Optional<BackupMetadata> optional =
                repository.findByOriginalStorageId(originalStorageId);

        if (optional.isEmpty()) {

            return Map.of(
                    "status", "NOT_FOUND",
                    "message", "No backup exists for this file"
            );
        }

        BackupMetadata backup = optional.get();

        return Map.of(
                "backupId", backup.getId().toString(),
                "originalStorageId", backup.getOriginalStorageId(),
                "backupStorageId", backup.getBackupStorageId(),
                "sha256Hash", backup.getSha256Hash(),
                "createdAt", backup.getCreatedAt().toString(),
                "status", backup.getStatus()
        );
    }

    // VERIFY CLOUD BACKUP

    public Map<String, Object> verifyBackup(
            String originalStorageId)
            throws IOException, NoSuchAlgorithmException {

        Optional<BackupMetadata> optional =
                repository.findByOriginalStorageId(originalStorageId);

        if (optional.isEmpty()) {

            return Map.of(
                    "status", "BACKUP_NOT_FOUND",
                    "message", "No backup record exists"
            );
        }

        BackupMetadata metadata = optional.get();

        String backupId = metadata.getBackupStorageId();

        if (!cloudStorage.backupFileExists(backupId)) {

            return Map.of(
                    "status", "BACKUP_MISSING",
                    "message", "Cloud backup is missing"
            );
        }

        byte[] content = cloudStorage.downloadBackupFile(backupId);

        String actualHash = calculateHash(content);

        boolean valid = actualHash.equalsIgnoreCase(
                metadata.getSha256Hash()
        );

        return Map.of(
                "status", valid ? "VERIFIED" : "CORRUPTED",
                "message", valid
                        ? "Cloud backup integrity verified"
                        : "Cloud backup integrity check failed",
                "expectedSHA256", metadata.getSha256Hash(),
                "actualSHA256", actualHash
        );
    }

    // RESTORE FROM CLOUD BACKUP

    public Map<String, Object> restoreFile(
            String originalStorageId)
            throws IOException, NoSuchAlgorithmException {

        Optional<BackupMetadata> optional =
                repository.findByOriginalStorageId(originalStorageId);

        if (optional.isEmpty()) {

            return Map.of(
                    "status", "BACKUP_NOT_FOUND",
                    "message", "No backup is available"
            );
        }

        BackupMetadata metadata = optional.get();

        String backupId = metadata.getBackupStorageId();

        if (!cloudStorage.backupFileExists(backupId)) {

            return Map.of(
                    "status", "BACKUP_MISSING",
                    "message", "Cloud backup does not exist"
            );
        }

        byte[] backupContent =
                cloudStorage.downloadBackupFile(backupId);

        String backupHash = calculateHash(backupContent);

        if (!backupHash.equalsIgnoreCase(metadata.getSha256Hash())) {

            return Map.of(
                    "status", "BACKUP_CORRUPTED",
                    "message", "Backup integrity verification failed"
            );
        }

        // Check whether original file is already healthy

        if (storageService.fileExists(originalStorageId)) {

            String originalHash =
                    storageService.calculateSHA256(originalStorageId);

            if (originalHash.equalsIgnoreCase(
                    metadata.getSha256Hash())) {

                return Map.of(
                        "status", "ALREADY_INTACT",
                        "message", "Original cloud file is already healthy"
                );
            }
        }

        // Restore verified backup

        cloudStorage.restoreFile(originalStorageId);

        String restoredHash =
                storageService.calculateSHA256(originalStorageId);

        if (!restoredHash.equalsIgnoreCase(
                metadata.getSha256Hash())) {

            return Map.of(
                    "status", "RESTORE_FAILED",
                    "message", "Restored file verification failed"
            );
        }

        return Map.of(
                "status", "RESTORED",
                "message", "File successfully restored from cloud backup",
                "originalStorageId", originalStorageId,
                "restoredSHA256", restoredHash
        );
    }

    // SHA-256 CALCULATION

    private String calculateHash(byte[] content)
            throws NoSuchAlgorithmException {

        MessageDigest digest =
                MessageDigest.getInstance("SHA-256");

        return HexFormat.of().formatHex(
                digest.digest(content)
        );
    }

    // CLEANUP AFTER FAILED UPLOAD

    public void deleteBackupForOriginal(
            String originalStorageId) throws IOException {

        Optional<BackupMetadata> optional =
                repository.findByOriginalStorageId(originalStorageId);

        if (optional.isPresent()) {

            BackupMetadata metadata = optional.get();

            cloudStorage.deleteBackup(
                    metadata.getBackupStorageId()
            );

            repository.delete(metadata);
        }
    }
}