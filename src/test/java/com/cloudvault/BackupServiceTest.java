package com.cloudvault;

import com.cloudvault.entity.BackupMetadata;
import com.cloudvault.repository.BackupMetadataRepository;
import com.cloudvault.service.BackupService;
import com.cloudvault.service.B2ObjectStorageService;
import com.cloudvault.service.FileStorageService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BackupServiceTest {

    @Mock
    private BackupMetadataRepository repository;

    @Mock
    private FileStorageService storageService;

    @Mock
    private B2ObjectStorageService cloudStorage;

    @InjectMocks
    private BackupService backupService;

    private String storageId;
    private byte[] fileContent;
    private String originalHash;

    @BeforeEach
    void setUp() throws Exception {

        storageId = "test-file-123";

        fileContent = "CLOUDVAULT TEST BACKUP"
                .getBytes(StandardCharsets.UTF_8);

        MessageDigest digest = MessageDigest.getInstance("SHA-256");

        originalHash = HexFormat.of().formatHex(
                digest.digest(fileContent)
        );

        when(storageService.fileExists(storageId))
                .thenReturn(true);

        when(repository.findByOriginalStorageId(storageId))
                .thenReturn(Optional.empty());
    }

    @Test
    void shouldCreateAndVerifyBackupSuccessfully() {

        when(cloudStorage.backupFileExists(anyString()))
                .thenReturn(true);

        when(cloudStorage.downloadBackupFile(anyString()))
                .thenReturn(fileContent);

        when(repository.save(any(BackupMetadata.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        BackupMetadata result = backupService.createBackup(
                storageId,
                originalHash
        );

        assertNotNull(result);

        assertEquals(originalHash, result.getSha256Hash());

        assertNotEquals(
                storageId,
                result.getBackupStorageId()
        );

        verify(cloudStorage).backupFile(
                eq(storageId),
                anyString()
        );

        verify(cloudStorage).backupFileExists(anyString());

        verify(cloudStorage).downloadBackupFile(anyString());

        verify(repository).save(any(BackupMetadata.class));
    }

    @Test
    void shouldReplaceExistingBackupAndDeleteOnlyPreviousBackup() {

        String oldBackupId = "previous-valid-backup";

        BackupMetadata existing = new BackupMetadata(
                storageId,
                oldBackupId,
                originalHash
        );

        when(repository.findByOriginalStorageId(storageId))
                .thenReturn(Optional.of(existing));

        when(cloudStorage.backupFileExists(anyString()))
                .thenReturn(true);

        when(cloudStorage.downloadBackupFile(anyString()))
                .thenReturn(fileContent);

        when(repository.save(any(BackupMetadata.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        BackupMetadata result = backupService.createBackup(
                storageId,
                originalHash
        );

        assertNotNull(result);

        assertSame(existing, result);

        assertNotEquals(
                oldBackupId,
                result.getBackupStorageId()
        );

        assertEquals(
                originalHash,
                result.getSha256Hash()
        );

        assertEquals(
                "AVAILABLE",
                result.getStatus()
        );

        verify(cloudStorage).deleteBackup(oldBackupId);

        verify(cloudStorage, never()).deleteBackup(
                result.getBackupStorageId()
        );

        verify(repository).save(existing);
    }

    @Test
    void shouldRejectBackupWhenCloudObjectIsMissing() {

        when(cloudStorage.backupFileExists(anyString()))
                .thenReturn(false);

        assertThrows(
                IllegalStateException.class,
                () -> backupService.createBackup(storageId, originalHash)
        );

        verify(repository, never()).save(any(BackupMetadata.class));

        verify(cloudStorage).deleteBackup(anyString());
    }

    @Test
    void shouldRejectBackupWhenChecksumDoesNotMatch() {

        when(cloudStorage.backupFileExists(anyString()))
                .thenReturn(true);

        when(cloudStorage.downloadBackupFile(anyString()))
                .thenReturn(
                        "CORRUPTED CONTENT".getBytes(StandardCharsets.UTF_8)
                );

        assertThrows(
                IllegalStateException.class,
                () -> backupService.createBackup(storageId, originalHash)
        );

        verify(repository, never()).save(any(BackupMetadata.class));

        verify(cloudStorage).deleteBackup(anyString());
    }

    @Test
    void shouldPreserveExistingBackupWhenReplacementFails() {

        String oldBackupId = "previous-valid-backup";

        BackupMetadata existing = new BackupMetadata(
                storageId,
                oldBackupId,
                originalHash
        );

        when(repository.findByOriginalStorageId(storageId))
                .thenReturn(Optional.of(existing));

        when(cloudStorage.backupFileExists(anyString()))
                .thenReturn(true);

        when(cloudStorage.downloadBackupFile(anyString()))
                .thenReturn(
                        "CORRUPTED CONTENT".getBytes(StandardCharsets.UTF_8)
                );

        assertThrows(
                IllegalStateException.class,
                () -> backupService.createBackup(storageId, originalHash)
        );

        assertEquals(oldBackupId, existing.getBackupStorageId());

        verify(cloudStorage, never()).deleteBackup(oldBackupId);

        verify(cloudStorage).deleteBackup(argThat(
                id -> !oldBackupId.equals(id)
        ));
    }
}