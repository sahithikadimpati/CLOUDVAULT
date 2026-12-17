package com.cloudvault.service;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.*;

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

    public void backupFile(String storageId) {

        HeadObjectResponse originalMetadata = primaryClient.headObject(
                HeadObjectRequest.builder()
                        .bucket(primaryBucket)
                        .key(storageId)
                        .build()
        );

        byte[] content = downloadFile(storageId);

        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(backupBucket)
                .key(storageId)
                .contentType(originalMetadata.contentType())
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

    public void restoreFile(String storageId) {

        HeadObjectResponse backupMetadata = backupClient.headObject(
                HeadObjectRequest.builder()
                        .bucket(backupBucket)
                        .key(storageId)
                        .build()
        );

        byte[] content = downloadBackupFile(storageId);

        String contentType = backupMetadata.contentType();

        if (contentType == null || contentType.isBlank()) {
            contentType = "application/octet-stream";
        }

        uploadFile(
                storageId,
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