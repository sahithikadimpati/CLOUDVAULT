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
    }

    @Test
    void shouldCreateAndVerifyBackupSuccessfully() throws Exception {

        when(cloudStorage.backupFileExists(storageId))
                .thenReturn(true);

        when(cloudStorage.downloadBackupFile(storageId))
                .thenReturn(fileContent);

        when(repository.save(any(BackupMetadata.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        BackupMetadata result = backupService.createBackup(
                storageId,
                originalHash
        );

        assertNotNull(result);

        assertEquals(originalHash, result.getSha256Hash());

        verify(cloudStorage).backupFile(storageId);
        verify(cloudStorage).backupFileExists(storageId);
        verify(cloudStorage).downloadBackupFile(storageId);

        verify(repository).save(any(BackupMetadata.class));

        verify(cloudStorage, never()).deleteBackup(storageId);
    }

    @Test
    void shouldRejectBackupWhenCloudObjectIsMissing() throws Exception {

        when(cloudStorage.backupFileExists(storageId))
                .thenReturn(false);

        assertThrows(
                IllegalStateException.class,
                () -> backupService.createBackup(storageId, originalHash)
        );

        verify(repository, never()).save(any(BackupMetadata.class));

        verify(cloudStorage).deleteBackup(storageId);
    }

    @Test
    void shouldRejectBackupWhenChecksumDoesNotMatch() throws Exception {

        when(cloudStorage.backupFileExists(storageId))
                .thenReturn(true);

        when(cloudStorage.downloadBackupFile(storageId))
                .thenReturn(
                        "CORRUPTED CONTENT".getBytes(StandardCharsets.UTF_8)
                );

        assertThrows(
                IllegalStateException.class,
                () -> backupService.createBackup(storageId, originalHash)
        );

        verify(repository, never()).save(any(BackupMetadata.class));

        verify(cloudStorage).deleteBackup(storageId);
    }
}