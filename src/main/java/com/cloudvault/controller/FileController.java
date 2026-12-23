package com.cloudvault.controller;

import com.cloudvault.entity.FileMetadata;
import com.cloudvault.entity.UserAccount;

import com.cloudvault.repository.FileMetadataRepository;
import com.cloudvault.repository.UserAccountRepository;

import com.cloudvault.service.FileMetadataService;
import com.cloudvault.service.FileStorageService;
import com.cloudvault.service.FileIntegrityService;
import com.cloudvault.service.BackupService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

import org.springframework.beans.factory.annotation.Value;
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
@Tag(
        name = "File Management",
        description = "Secure cloud file storage, file versioning, SHA-256 integrity verification, automatic backup and recovery."
)
@SecurityRequirement(name = "basicAuth")
public class FileController {

    private final FileStorageService storageService;
    private final FileMetadataService metadataService;
    private final FileIntegrityService integrityService;
    private final BackupService backupService;
    private final FileMetadataRepository fileMetadataRepository;
    private final UserAccountRepository userAccountRepository;

    @Value("${cloudvault.recovery.simulation.enabled:false}")
    private boolean recoverySimulationEnabled;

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

    // ==========================================
    // AUTHENTICATED USER RESOLUTION
    // ==========================================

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

    // ==========================================
    // FILE OWNERSHIP VALIDATION
    // ==========================================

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

    // ==========================================
    // UPLOAD FILE + AUTOMATIC CLOUD BACKUP
    // ==========================================

    @Operation(
            summary = "Upload a file",
            description = """
                    Uploads a file to primary cloud storage.
                    Calculates its SHA-256 checksum, creates an automatic
                    cloud backup and saves metadata with version information.
                    """
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "File uploaded and backed up successfully"),
            @ApiResponse(responseCode = "400", description = "Empty or invalid file"),
            @ApiResponse(responseCode = "401", description = "Authentication required"),
            @ApiResponse(responseCode = "403", description = "Registered user account required"),
            @ApiResponse(responseCode = "500", description = "Upload or storage operation failed")
    })
    @PostMapping(
            value = "/upload",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public ResponseEntity<Map<String, String>> uploadFile(
            @Parameter(description = "File to upload", required = true)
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

    // ==========================================
    // LIST USER FILES
    // ==========================================

    @Operation(
            summary = "List user files",
            description = "Returns all files belonging exclusively to the authenticated user."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Files retrieved successfully"),
            @ApiResponse(responseCode = "401", description = "Authentication required"),
            @ApiResponse(responseCode = "403", description = "Registered user account required")
    })
    @GetMapping
    public ResponseEntity<List<FileMetadata>> getAllFiles(
            Authentication authentication) {

        UserAccount user = currentUser(authentication);

        return ResponseEntity.ok(
                metadataService.getAllFiles(user)
        );
    }

    // ==========================================
    // FILE VERSION HISTORY
    // ==========================================

    @Operation(
            summary = "Get file version history",
            description = "Retrieves all stored versions of a filename belonging to the authenticated user."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Version history retrieved successfully"),
            @ApiResponse(responseCode = "401", description = "Authentication required")
    })
    @GetMapping("/versions")
    public ResponseEntity<List<FileMetadata>> getFileVersions(
            @Parameter(description = "Original filename whose versions should be retrieved", required = true)
            @RequestParam String filename,
            Authentication authentication) {

        UserAccount user = currentUser(authentication);

        return ResponseEntity.ok(
                metadataService.getFileVersions(filename, user)
        );
    }

    // ==========================================
    // VERIFY FILE INTEGRITY
    // ==========================================

    @Operation(
            summary = "Verify file integrity",
            description = "Calculates and verifies the SHA-256 checksum of a stored file to detect corruption or unexpected modification."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Integrity verification completed"),
            @ApiResponse(responseCode = "400", description = "Invalid storage ID"),
            @ApiResponse(responseCode = "401", description = "Authentication required"),
            @ApiResponse(responseCode = "404", description = "File not found")
    })
    @GetMapping("/{storageId}/verify")
    public ResponseEntity<Map<String, Object>> verifyFile(
            @Parameter(description = "UUID of the stored file", required = true)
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

    // ==========================================
    // GET BACKUP INFORMATION
    // ==========================================

    @Operation(
            summary = "Get backup details",
            description = "Retrieves backup metadata associated with a stored file."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Backup details retrieved successfully"),
            @ApiResponse(responseCode = "400", description = "Invalid storage ID"),
            @ApiResponse(responseCode = "401", description = "Authentication required"),
            @ApiResponse(responseCode = "404", description = "File not found")
    })
    @GetMapping("/{storageId}/backup")
    public ResponseEntity<Map<String, Object>> getBackupDetails(
            @Parameter(description = "UUID of the original stored file", required = true)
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

    // ==========================================
    // VERIFY BACKUP INTEGRITY
    // ==========================================

    @Operation(
            summary = "Verify backup integrity",
            description = "Checks backup availability and verifies its integrity against the original file."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Backup verification completed"),
            @ApiResponse(responseCode = "400", description = "Invalid storage ID"),
            @ApiResponse(responseCode = "401", description = "Authentication required"),
            @ApiResponse(responseCode = "404", description = "Backup not found"),
            @ApiResponse(responseCode = "409", description = "Backup corruption detected")
    })
    @GetMapping("/{storageId}/backup/verify")
    public ResponseEntity<Map<String, Object>> verifyBackup(
            @Parameter(description = "UUID of the original stored file", required = true)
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

    // ==========================================
    // SIMULATE PRIMARY STORAGE FAILURE
    // ==========================================

    @Operation(
            summary = "Simulate primary storage failure",
            description = """
                    Simulates primary storage loss for an authenticated user's file.
                    Deletes only the primary cloud object. The backup object and
                    database metadata are preserved for recovery testing.
                    This operation must be explicitly enabled through configuration.
                    """
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Primary storage loss simulated"),
            @ApiResponse(responseCode = "400", description = "Invalid storage ID"),
            @ApiResponse(responseCode = "403", description = "Simulation is disabled"),
            @ApiResponse(responseCode = "404", description = "File not found or primary object unavailable")
    })
    @PostMapping("/{storageId}/simulate-primary-loss")
    public ResponseEntity<Map<String, Object>> simulatePrimaryLoss(
            @Parameter(description = "UUID of the stored file", required = true)
            @PathVariable String storageId,
            Authentication authentication) {

        if (!recoverySimulationEnabled) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(
                    Map.of(
                            "status", "SIMULATION_DISABLED",
                            "message", "Recovery simulation is disabled"
                    )
            );
        }

        if (!isValidStorageId(storageId)) {
            return ResponseEntity.badRequest().body(
                    Map.of(
                            "status", "INVALID_ID",
                            "message", "Invalid storage ID"
                    )
            );
        }

        requireOwnedFile(storageId, authentication);

        if (!storageService.fileExists(storageId)) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(
                    Map.of(
                            "status", "PRIMARY_ALREADY_MISSING",
                            "message", "Primary file is already unavailable"
                    )
            );
        }

        storageService.deleteStoredFile(storageId);

        return ResponseEntity.ok(Map.of(
                "status", "PRIMARY_LOSS_SIMULATED",
                "storageId", storageId,
                "primaryAvailable", false,
                "backupPreserved", true,
                "message", "Primary object deleted. Backup and metadata preserved."
        ));
    }

    // ==========================================
    // RESTORE FILE FROM CLOUD BACKUP
    // ==========================================

    @Operation(
            summary = "Restore file from backup",
            description = """
                    Restores a file using its cloud backup when recovery
                    is necessary. The operation checks backup availability
                    and handles corrupted or missing backups.
                    """
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Restore operation completed"),
            @ApiResponse(responseCode = "400", description = "Invalid storage ID"),
            @ApiResponse(responseCode = "401", description = "Authentication required"),
            @ApiResponse(responseCode = "404", description = "Backup not found"),
            @ApiResponse(responseCode = "409", description = "Backup corrupted or restoration failed")
    })
    @PostMapping("/{storageId}/restore")
    public ResponseEntity<Map<String, Object>> restoreFile(
            @Parameter(description = "UUID of the stored file", required = true)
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

    // ==========================================
    // DOWNLOAD FILE FROM CLOUD
    // ==========================================

    @Operation(
            summary = "Download a file",
            description = "Downloads a file from cloud storage after validating its UUID and verifying ownership."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "File downloaded successfully"),
            @ApiResponse(responseCode = "400", description = "Invalid storage ID"),
            @ApiResponse(responseCode = "401", description = "Authentication required"),
            @ApiResponse(responseCode = "404", description = "File not found")
    })
    @GetMapping("/{storageId}")
    public ResponseEntity<Resource> downloadFile(
            @Parameter(description = "UUID of the stored file", required = true)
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

    // ==========================================
    // STORAGE ID VALIDATION
    // ==========================================

    private boolean isValidStorageId(String storageId) {

        return storageId != null &&
                storageId.matches(
                        "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}"
                );
    }
}