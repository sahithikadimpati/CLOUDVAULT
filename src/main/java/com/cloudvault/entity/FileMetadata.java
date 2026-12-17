package com.cloudvault.entity;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "files")
public class FileMetadata {

    @Id
    private UUID id;

    @Column(nullable = false)
    private String originalFilename;

    @Column(nullable = false, unique = true)
    private String storageId;

    private String contentType;

    private Long fileSize;

    private String sha256Hash;

    @Column(name = "version_number")
    private Integer versionNumber = 1;

    @Column(nullable = false)
    private LocalDateTime uploadedAt;

    // File owner
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id")
    private UserAccount owner;

    protected FileMetadata() {
    }

    public FileMetadata(
            String originalFilename,
            String storageId,
            String contentType,
            Long fileSize,
            String sha256Hash,
            Integer versionNumber) {

        this.originalFilename = originalFilename;
        this.storageId = storageId;
        this.contentType = contentType;
        this.fileSize = fileSize;
        this.sha256Hash = sha256Hash;
        this.versionNumber = versionNumber;
    }

    @PrePersist
    public void beforeSaving() {

        if (id == null) {
            id = UUID.randomUUID();
        }

        if (uploadedAt == null) {
            uploadedAt = LocalDateTime.now();
        }

        if (versionNumber == null || versionNumber < 1) {
            versionNumber = 1;
        }
    }

    @PostLoad
    public void afterLoading() {

        if (versionNumber == null) {
            versionNumber = 1;
        }
    }

    public UUID getId() {
        return id;
    }

    public String getOriginalFilename() {
        return originalFilename;
    }

    public String getStorageId() {
        return storageId;
    }

    public String getContentType() {
        return contentType;
    }

    public Long getFileSize() {
        return fileSize;
    }

    public String getSha256Hash() {
        return sha256Hash;
    }

    public Integer getVersionNumber() {
        return versionNumber;
    }

    public LocalDateTime getUploadedAt() {
        return uploadedAt;
    }

    @JsonIgnore
    public UserAccount getOwner() {
        return owner;
    }

    public void setOwner(UserAccount owner) {
        this.owner = owner;
    }
}