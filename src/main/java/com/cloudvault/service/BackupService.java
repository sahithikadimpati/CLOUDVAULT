package com.cloudvault.service;

import com.cloudvault.entity.BackupMetadata;
import com.cloudvault.repository.BackupMetadataRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class BackupService {

    private static final Logger logger =
            LoggerFactory.getLogger(BackupService.class);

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

    @Transactional
    public BackupMetadata createBackup(
            String originalStorageId,
            String sha256Hash) {

        if (!storageService.fileExists(originalStorageId)) {
            throw new IllegalStateException("Original file not found");
        }

        Optional<BackupMetadata> existingBackup =
                repository.findByOriginalStorageId(originalStorageId);

        // Capture the old ID BEFORE modifying existing metadata.
        String previousBackupId = existingBackup
                .map(BackupMetadata::getBackupStorageId)
                .orElse(null);

        String temporaryBackupId = UUID.randomUUID().toString();

        boolean temporaryBackupCreated = false;

        try {

            cloudStorage.backupFile(
                    originalStorageId,
                    temporaryBackupId
            );

            temporaryBackupCreated = true;

            if (!cloudStorage.backupFileExists(temporaryBackupId)) {
                throw new IllegalStateException(
                        "Backup object was not created"
                );
            }

            byte[] backupContent =
                    cloudStorage.downloadBackupFile(temporaryBackupId);

            String backupHash = calculateHash(backupContent);

            if (!backupHash.equalsIgnoreCase(sha256Hash)) {
                throw new IllegalStateException(
                        "Backup checksum verification failed"
                );
            }

            BackupMetadata metadata;

            if (existingBackup.isPresent()) {

                metadata = existingBackup.get();

                metadata.setBackupStorageId(temporaryBackupId);
                metadata.setSha256Hash(sha256Hash);
                metadata.setStatus("AVAILABLE");

            } else {

                metadata = new BackupMetadata(
                        originalStorageId,
                        temporaryBackupId,
                        sha256Hash
                );
            }

            BackupMetadata savedMetadata =
                    repository.save(metadata);

            registerBackupCleanup(
                    temporaryBackupId,
                    previousBackupId
            );

            return savedMetadata;

        } catch (RuntimeException exception) {

            if (temporaryBackupCreated) {
                safelyDeleteBackup(temporaryBackupId);
            }

            throw exception;
        }
    }

    private void registerBackupCleanup(
            String temporaryBackupId,
            String previousBackupId) {

        if (TransactionSynchronizationManager.isSynchronizationActive()) {

            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {

                        @Override
                        public void afterCommit() {

                            if (previousBackupId != null) {
                                safelyDeleteBackup(previousBackupId);
                            }
                        }

                        @Override
                        public void afterCompletion(int status) {

                            if (status != STATUS_COMMITTED) {
                                safelyDeleteBackup(temporaryBackupId);
                            }
                        }
                    }
            );

        } else {

            // Fallback for direct service invocation outside a transaction.
            if (previousBackupId != null) {
                safelyDeleteBackup(previousBackupId);
            }
        }
    }

    private void safelyDeleteBackup(String backupId) {

        try {
            cloudStorage.deleteBackup(backupId);

        } catch (RuntimeException exception) {

            logger.error(
                    "Could not delete backup object: {}",
                    backupId,
                    exception
            );
        }
    }

    public Map<String, Object> getBackupDetails(String originalStorageId) {

        Optional<BackupMetadata> optional =
                repository.findByOriginalStorageId(originalStorageId);

        if (optional.isEmpty()) {
            return Map.of(
                    "status", "NOT_FOUND",
                    "message", "Backup metadata not found"
            );
        }

        BackupMetadata metadata = optional.get();

        return Map.of(
                "status", metadata.getStatus(),
                "originalStorageId", metadata.getOriginalStorageId(),
                "backupStorageId", metadata.getBackupStorageId(),
                "sha256Hash", metadata.getSha256Hash(),
                "createdAt", metadata.getCreatedAt()
        );
    }

    public Map<String, Object> verifyBackup(String originalStorageId) {

        Optional<BackupMetadata> optional =
                repository.findByOriginalStorageId(originalStorageId);

        if (optional.isEmpty()) {
            return Map.of(
                    "status", "NOT_FOUND",
                    "message", "Backup metadata not found"
            );
        }

        BackupMetadata metadata = optional.get();

        String backupId = metadata.getBackupStorageId();

        if (!cloudStorage.backupFileExists(backupId)) {
            return Map.of(
                    "status", "MISSING",
                    "message", "Backup object is missing"
            );
        }

        byte[] backupContent =
                cloudStorage.downloadBackupFile(backupId);

        String actualHash = calculateHash(backupContent);

        boolean verified = actualHash.equalsIgnoreCase(
                metadata.getSha256Hash()
        );

        if (!verified) {
            return Map.of(
                    "status", "CORRUPTED",
                    "message", "Backup checksum mismatch"
            );
        }

        return Map.of(
                "status", "VERIFIED",
                "message", "Backup integrity verified"
        );
    }

    public Map<String, Object> restoreFile(String originalStorageId) {

        Optional<BackupMetadata> optional =
                repository.findByOriginalStorageId(originalStorageId);

        if (optional.isEmpty()) {
            return Map.of(
                    "status", "NOT_FOUND",
                    "message", "Backup metadata not found"
            );
        }

        BackupMetadata metadata = optional.get();

        String backupId = metadata.getBackupStorageId();

        if (!cloudStorage.backupFileExists(backupId)) {
            return Map.of(
                    "status", "NOT_FOUND",
                    "message", "Backup object not found"
            );
        }

        byte[] backupContent =
                cloudStorage.downloadBackupFile(backupId);

        String backupHash = calculateHash(backupContent);

        if (!backupHash.equalsIgnoreCase(metadata.getSha256Hash())) {
            return Map.of(
                    "status", "CORRUPTED",
                    "message", "Backup checksum verification failed"
            );
        }

        if (storageService.fileExists(originalStorageId)) {

            String originalHash =
                    calculateStoredFileHash(originalStorageId);

            if (originalHash.equalsIgnoreCase(backupHash)) {
                return Map.of(
                        "status", "ALREADY_INTACT",
                        "message", "Original file is already intact"
                );
            }
        }

        try {

            cloudStorage.restoreFile(
                    originalStorageId,
                    backupId
            );

            String restoredHash =
                    calculateStoredFileHash(originalStorageId);

            if (!restoredHash.equalsIgnoreCase(backupHash)) {
                return Map.of(
                        "status", "RESTORE_FAILED",
                        "message", "Restored file checksum mismatch"
                );
            }

            return Map.of(
                    "status", "RESTORED",
                    "message", "File successfully restored"
            );

        } catch (RuntimeException exception) {

            logger.error(
                    "File restoration failed for {}",
                    originalStorageId,
                    exception
            );

            return Map.of(
                    "status", "RESTORE_FAILED",
                    "message", "File restoration failed"
            );
        }
    }

    @Transactional
    public void deleteBackupForOriginal(String originalStorageId) {

        Optional<BackupMetadata> optional =
                repository.findByOriginalStorageId(originalStorageId);

        if (optional.isPresent()) {

            BackupMetadata metadata = optional.get();

            String backupId = metadata.getBackupStorageId();

            repository.delete(metadata);

            if (TransactionSynchronizationManager.isSynchronizationActive()) {

                TransactionSynchronizationManager.registerSynchronization(
                        new TransactionSynchronization() {

                            @Override
                            public void afterCommit() {
                                safelyDeleteBackup(backupId);
                            }
                        }
                );

            } else {
                safelyDeleteBackup(backupId);
            }
        }
    }

    private String calculateStoredFileHash(String storageId) {

        try {
            return storageService.calculateSHA256(storageId);

        } catch (NoSuchAlgorithmException exception) {

            throw new IllegalStateException(
                    "SHA-256 algorithm unavailable",
                    exception
            );

        } catch (java.io.IOException exception) {

            throw new IllegalStateException(
                    "Could not read stored file for integrity verification",
                    exception
            );
        }
    }

    private String calculateHash(byte[] content) {

        try {

            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            return HexFormat.of().formatHex(
                    digest.digest(content)
            );

        } catch (NoSuchAlgorithmException exception) {

            throw new IllegalStateException(
                    "SHA-256 algorithm unavailable",
                    exception
            );
        }
    }
}