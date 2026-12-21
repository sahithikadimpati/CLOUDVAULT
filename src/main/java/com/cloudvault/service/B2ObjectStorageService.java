package com.cloudvault.service;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;

import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

@Service
public class B2ObjectStorageService {

    private final S3Client primaryClient;
    private final S3Client backupClient;

    @Value("${cloudvault.storage.b2.primary-bucket}")
    private String primaryBucket;

    @Value("${cloudvault.storage.b2.backup-bucket}")
    private String backupBucket;

    public B2ObjectStorageService(
            @Qualifier("primaryS3Client") S3Client primaryClient,
            @Qualifier("backupS3Client") S3Client backupClient) {

        this.primaryClient = primaryClient;
        this.backupClient = backupClient;
    }

    public void uploadFile(
            String storageId,
            byte[] content,
            String contentType) {

        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(primaryBucket)
                .key(storageId)
                .contentType(contentType)
                .build();

        primaryClient.putObject(
                request,
                RequestBody.fromBytes(content)
        );
    }

    public byte[] downloadFile(String storageId) {

        GetObjectRequest request = GetObjectRequest.builder()
                .bucket(primaryBucket)
                .key(storageId)
                .build();

        ResponseBytes<GetObjectResponse> response =
                primaryClient.getObjectAsBytes(request);

        return response.asByteArray();
    }

    // STREAMING SHA-256 CALCULATION
    // Does not load the entire cloud file into memory.

    public String calculateSHA256(String storageId)
            throws IOException, NoSuchAlgorithmException {

        if (storageId == null || storageId.isBlank()) {
            throw new IllegalArgumentException(
                    "Storage ID is required"
            );
        }

        MessageDigest digest = MessageDigest.getInstance("SHA-256");

        GetObjectRequest request = GetObjectRequest.builder()
                .bucket(primaryBucket)
                .key(storageId)
                .build();

        try (ResponseInputStream<GetObjectResponse> inputStream =
                     primaryClient.getObject(request)) {

            byte[] buffer = new byte[8192];

            int bytesRead;

            while ((bytesRead = inputStream.read(buffer)) != -1) {
                digest.update(buffer, 0, bytesRead);
            }
        }

        return HexFormat.of().formatHex(digest.digest());
    }

    // Backward-compatible method.

    public void backupFile(String storageId) {
        backupFile(storageId, storageId);
    }

    public void backupFile(
            String originalStorageId,
            String backupStorageId) {

        HeadObjectResponse originalMetadata = primaryClient.headObject(
                HeadObjectRequest.builder()
                        .bucket(primaryBucket)
                        .key(originalStorageId)
                        .build()
        );

        byte[] content = downloadFile(originalStorageId);

        String contentType = originalMetadata.contentType();

        if (contentType == null || contentType.isBlank()) {
            contentType = "application/octet-stream";
        }

        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(backupBucket)
                .key(backupStorageId)
                .contentType(contentType)
                .build();

        backupClient.putObject(
                request,
                RequestBody.fromBytes(content)
        );
    }

    public byte[] downloadBackupFile(String storageId) {

        GetObjectRequest request = GetObjectRequest.builder()
                .bucket(backupBucket)
                .key(storageId)
                .build();

        ResponseBytes<GetObjectResponse> response =
                backupClient.getObjectAsBytes(request);

        return response.asByteArray();
    }

    // Backward-compatible method.

    public void restoreFile(String storageId) {
        restoreFile(storageId, storageId);
    }

    public void restoreFile(
            String originalStorageId,
            String backupStorageId) {

        HeadObjectResponse backupMetadata = backupClient.headObject(
                HeadObjectRequest.builder()
                        .bucket(backupBucket)
                        .key(backupStorageId)
                        .build()
        );

        byte[] content = downloadBackupFile(backupStorageId);

        String contentType = backupMetadata.contentType();

        if (contentType == null || contentType.isBlank()) {
            contentType = "application/octet-stream";
        }

        uploadFile(
                originalStorageId,
                content,
                contentType
        );
    }

    public void deleteFile(String storageId) {

        primaryClient.deleteObject(
                DeleteObjectRequest.builder()
                        .bucket(primaryBucket)
                        .key(storageId)
                        .build()
        );
    }

    public void deleteBackup(String storageId) {

        backupClient.deleteObject(
                DeleteObjectRequest.builder()
                        .bucket(backupBucket)
                        .key(storageId)
                        .build()
        );
    }

    public boolean fileExists(String storageId) {
        return objectExists(primaryClient, primaryBucket, storageId);
    }

    public boolean backupFileExists(String storageId) {
        return objectExists(backupClient, backupBucket, storageId);
    }

    private boolean objectExists(
            S3Client client,
            String bucket,
            String storageId) {

        try {
            client.headObject(
                    HeadObjectRequest.builder()
                            .bucket(bucket)
                            .key(storageId)
                            .build()
            );

            return true;

        } catch (S3Exception exception) {

            if (exception.statusCode() == 404) {
                return false;
            }

            throw exception;
        }
    }
}