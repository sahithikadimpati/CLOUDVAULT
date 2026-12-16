package com.cloudvault.service;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class FileStorageService {

    private final B2ObjectStorageService cloudStorage;

    public FileStorageService(B2ObjectStorageService cloudStorage) {
        this.cloudStorage = cloudStorage;
    }

    private void validateFile(MultipartFile file) {

        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("File cannot be empty");
        }

        long maxFileSize = 20L * 1024 * 1024;

        if (file.getSize() > maxFileSize) {
            throw new IllegalArgumentException(
                    "File size exceeds the maximum allowed limit of 20 MB"
            );
        }

        String filename = file.getOriginalFilename();

        if (filename == null || filename.isBlank()) {
            throw new IllegalArgumentException("Invalid filename");
        }

        if (filename.contains("../")
                || filename.contains("..\\")
                || filename.contains("/")
                || filename.contains("\\")) {
            throw new IllegalArgumentException(
                    "Invalid filename: path traversal detected"
            );
        }

        if (filename.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException(
                    "Filename contains invalid characters"
            );
        }
    }

    public String storeFile(MultipartFile file) throws IOException {

        validateFile(file);

        String storageId = UUID.randomUUID().toString();

        byte[] content = file.getBytes();

        String contentType = file.getContentType();

        if (contentType == null || contentType.isBlank()) {
            contentType = "application/octet-stream";
        }

        cloudStorage.uploadFile(
                storageId,
                content,
                contentType
        );

        return storageId;
    }

    public byte[] downloadFile(String storageId) {

        return cloudStorage.downloadFile(storageId);
    }

    public boolean fileExists(String storageId) {

        return cloudStorage.fileExists(storageId);
    }

    public String calculateSHA256(String storageId)
            throws NoSuchAlgorithmException {

        byte[] content = downloadFile(storageId);

        MessageDigest digest = MessageDigest.getInstance("SHA-256");

        byte[] hash = digest.digest(content);

        return HexFormat.of().formatHex(hash);
    }

    public void deleteStoredFile(String storageId) {

        cloudStorage.deleteFile(storageId);
    }
}