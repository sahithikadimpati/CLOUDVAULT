package com.cloudvault.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "file_backups")
public class BackupMetadata {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true)
    private String originalStorageId;

    @Column(nullable = false, unique = true)
    private String backupStorageId;

    @Column(nullable = false, length = 64)
    private String sha256Hash;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private String status;

    protected BackupMetadata() {
    }

    public BackupMetadata(
            String originalStorageId,
            String backupStorageId,
            String sha256Hash) {

        this.originalStorageId = originalStorageId;
        this.backupStorageId = backupStorageId;
        this.sha256Hash = sha256Hash;
        this.status = "AVAILABLE";
    }

    @PrePersist
    public void beforeSaving() {

        if (id == null) {
            id = UUID.randomUUID();
        }

        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }

        if (status == null) {
            status = "AVAILABLE";
        }
    }

    public UUID getId() {
        return id;
    }

    public String getOriginalStorageId() {
        return originalStorageId;
    }

    public String getBackupStorageId() {
        return backupStorageId;
    }

    public String getSha256Hash() {
        return sha256Hash;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public void setBackupStorageId(String backupStorageId) {
        this.backupStorageId = backupStorageId;
    }

    public void setSha256Hash(String sha256Hash) {
        this.sha256Hash = sha256Hash;
    }
}