package com.cloudvault.controller;

import com.cloudvault.entity.FileMetadata;
import com.cloudvault.entity.UserAccount;

import com.cloudvault.repository.FileMetadataRepository;
import com.cloudvault.repository.UserAccountRepository;

import com.cloudvault.service.FileMetadataService;
import com.cloudvault.service.FileStorageService;
import com.cloudvault.service.FileIntegrityService;
import com.cloudvault.service.BackupService;

import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;

import org.springframework.security.core.Authentication;

import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.security.NoSuchAlgorithmException;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/files")
public class FileController {

    private final FileStorageService storageService;
    private final FileMetadataService metadataService;
    private final FileIntegrityService integrityService;
    private final BackupService backupService;
    private final FileMetadataRepository fileMetadataRepository;
    private final UserAccountRepository userAccountRepository;

    public FileController(
            FileStorageService storageService,
            FileMetadataService metadataService,
            FileIntegrityService integrityService,
            BackupService backupService,
            FileMetadataRepository fileMetadataRepository,
            UserAccountRepository userAccountRepository) {

        this.storageService = storageService;
        this.metadataService = metadataService;
        this.integrityService = integrityService;
        this.backupService = backupService;
        this.fileMetadataRepository = fileMetadataRepository;
        this.userAccountRepository = userAccountRepository;
    }

    // RESOLVE AUTHENTICATED DATABASE USER

    private UserAccount currentUser(Authentication authentication) {

        if (authentication == null || authentication.getName() == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Authentication is required"
            );
        }

        return userAccountRepository
                .findByUsernameIgnoreCase(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "A registered user account is required for file operations"
                ));
    }

    // VERIFY FILE OWNERSHIP

    private FileMetadata requireOwnedFile(
            String storageId,
            Authentication authentication) {

        UserAccount user = currentUser(authentication);

        return fileMetadataRepository
                .findByStorageIdAndOwner_Id(storageId, user.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "File not found"
                ));
    }

    // UPLOAD FILE + AUTOMATIC CLOUD BACKUP

    @PostMapping(
            value = "/upload",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<Map<String, String>> uploadFile(
            @RequestParam("file") MultipartFile file,
            Authentication authentication)
            throws IOException, NoSuchAlgorithmException {

        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Please select a non-empty file"
            );
        }

        UserAccount user = currentUser(authentication);

        String storageId = storageService.storeFile(file);

        try {

            String hash =
                    storageService.calculateSHA256(storageId);

            String filename = file.getOriginalFilename();

            if (filename == null || filename.isBlank()) {
                filename = "unnamed-file";
            }

            backupService.createBackup(storageId, hash);

            FileMetadata savedMetadata =
                    metadataService.saveNewVersion(
                            filename,
                            storageId,
                            file.getContentType(),
                            file.getSize(),
                            hash,
                            user
                    );

            return ResponseEntity.status(HttpStatus.CREATED).body(Map.of(
                    "message", "File uploaded and backed up successfully",
                    "fileId", savedMetadata.getId().toString(),
                    "storageId", storageId,
                    "filename", filename,
                    "version", savedMetadata.getVersionNumber().toString(),
                    "sha256", hash,
                    "backupStatus", "AVAILABLE"
            ));

        } catch (NoSuchAlgorithmException | RuntimeException exception) {

            try {
                backupService.deleteBackupForOriginal(storageId);
            } catch (RuntimeException cleanupException) {
                exception.addSuppressed(cleanupException);
            }

            try {
                storageService.deleteStoredFile(storageId);
            } catch (RuntimeException cleanupException) {
                exception.addSuppressed(cleanupException);
            }

            throw exception;
        }
    }

    // LIST ONLY THE AUTHENTICATED USER'S FILES

    @GetMapping
    public ResponseEntity<List<FileMetadata>> getAllFiles(
            Authentication authentication) {

        UserAccount user = currentUser(authentication);

        return ResponseEntity.ok(
                metadataService.getAllFiles(user)
        );
    }

    // GET ONLY THE AUTHENTICATED USER'S VERSION HISTORY

    @GetMapping("/versions")
    public ResponseEntity<List<FileMetadata>> getFileVersions(
            @RequestParam String filename,
            Authentication authentication) {

        UserAccount user = currentUser(authentication);

        return ResponseEntity.ok(
                metadataService.getFileVersions(filename, user)
        );
    }

    // VERIFY FILE INTEGRITY

    @GetMapping("/{storageId}/verify")
    public ResponseEntity<Map<String, Object>> verifyFile(
            @PathVariable String storageId,
            Authentication authentication)
            throws IOException, NoSuchAlgorithmException {

        if (!isValidStorageId(storageId)) {
            return ResponseEntity.badRequest().body(
                    Map.of(
                            "status", "INVALID_ID",
                            "message", "Invalid storage ID"
                    )
            );
        }

        UserAccount user = currentUser(authentication);

        requireOwnedFile(storageId, authentication);

        Map<String, Object> result =
                integrityService.verifyFile(storageId, user.getId());

        String status = (String) result.get("status");

        if ("NOT_FOUND".equals(status) ||
                "MISSING".equals(status)) {

            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok(result);
    }

    // GET BACKUP INFORMATION

    @GetMapping("/{storageId}/backup")
    public ResponseEntity<Map<String, Object>> getBackupDetails(
            @PathVariable String storageId,
            Authentication authentication) {

        if (!isValidStorageId(storageId)) {
            return ResponseEntity.badRequest().body(
                    Map.of(
                            "status", "INVALID_ID",
                            "message", "Invalid storage ID"
                    )
            );
        }

        requireOwnedFile(storageId, authentication);

        return ResponseEntity.ok(
                backupService.getBackupDetails(storageId)
        );
    }

    // VERIFY BACKUP INTEGRITY

    @GetMapping("/{storageId}/backup/verify")
    public ResponseEntity<Map<String, Object>> verifyBackup(
            @PathVariable String storageId,
            Authentication authentication)
            throws IOException, NoSuchAlgorithmException {

        if (!isValidStorageId(storageId)) {
            return ResponseEntity.badRequest().body(
                    Map.of(
                            "status", "INVALID_ID",
                            "message", "Invalid storage ID"
                    )
            );
        }

        requireOwnedFile(storageId, authentication);

        Map<String, Object> result =
                backupService.verifyBackup(storageId);

        String status = (String) result.get("status");

        if ("BACKUP_NOT_FOUND".equals(status) ||
                "BACKUP_MISSING".equals(status)) {

            return ResponseEntity.notFound().build();
        }

        if ("CORRUPTED".equals(status)) {
            return ResponseEntity.status(409).body(result);
        }

        return ResponseEntity.ok(result);
    }

    // RESTORE FILE FROM CLOUD BACKUP

    @PostMapping("/{storageId}/restore")
    public ResponseEntity<Map<String, Object>> restoreFile(
            @PathVariable String storageId,
            Authentication authentication)
            throws IOException, NoSuchAlgorithmException {

        if (!isValidStorageId(storageId)) {
            return ResponseEntity.badRequest().body(
                    Map.of(
                            "status", "INVALID_ID",
                            "message", "Invalid storage ID"
                    )
            );
        }

        requireOwnedFile(storageId, authentication);

        Map<String, Object> result =
                backupService.restoreFile(storageId);

        String status = (String) result.get("status");

        if ("BACKUP_NOT_FOUND".equals(status) ||
                "BACKUP_MISSING".equals(status)) {

            return ResponseEntity.notFound().build();
        }

        if ("BACKUP_CORRUPTED".equals(status) ||
                "RESTORE_FAILED".equals(status)) {

            return ResponseEntity.status(409).body(result);
        }

        return ResponseEntity.ok(result);
    }

    // DOWNLOAD FILE FROM CLOUD

    @GetMapping("/{storageId}")
    public ResponseEntity<Resource> downloadFile(
            @PathVariable String storageId,
            Authentication authentication) {

        if (!isValidStorageId(storageId)) {
            return ResponseEntity.badRequest().build();
        }

        requireOwnedFile(storageId, authentication);

        if (!storageService.fileExists(storageId)) {
            return ResponseEntity.notFound().build();
        }

        byte[] content = storageService.downloadFile(storageId);

        ByteArrayResource resource =
                new ByteArrayResource(content);

        return ResponseEntity.ok()
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + storageId + "\""
                )
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .contentLength(content.length)
                .body(resource);
    }

    // STORAGE ID VALIDATION

    private boolean isValidStorageId(String storageId) {

        return storageId != null &&
                storageId.matches(
                        "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}"
                );
    }
}