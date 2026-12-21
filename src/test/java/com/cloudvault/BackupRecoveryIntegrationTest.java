package com.cloudvault;

import com.cloudvault.entity.BackupMetadata;
import com.cloudvault.service.BackupService;
import com.cloudvault.service.B2ObjectStorageService;
import com.cloudvault.service.FileStorageService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BackupRecoveryIntegrationTest {

    @Autowired
    private FileStorageService storageService;

    @Autowired
    private BackupService backupService;

    @MockitoBean
    private B2ObjectStorageService cloudStorage;

    private final Map<String, byte[]> primaryStorage =
            new ConcurrentHashMap<>();

    private final Map<String, byte[]> backupStorage =
            new ConcurrentHashMap<>();

    @BeforeEach
    void setUp() throws Exception {

        primaryStorage.clear();
        backupStorage.clear();

        when(cloudStorage.fileExists(anyString()))
                .thenAnswer(invocation ->
                        primaryStorage.containsKey(invocation.getArgument(0)));

        when(cloudStorage.backupFileExists(anyString()))
                .thenAnswer(invocation ->
                        backupStorage.containsKey(invocation.getArgument(0)));

        when(cloudStorage.downloadFile(anyString()))
                .thenAnswer(invocation -> {

                    byte[] content = primaryStorage.get(
                            invocation.getArgument(0)
                    );

                    if (content == null) {
                        throw new IllegalStateException(
                                "Original file not found"
                        );
                    }

                    return content.clone();
                });

        when(cloudStorage.downloadBackupFile(anyString()))
                .thenAnswer(invocation -> {

                    byte[] content = backupStorage.get(
                            invocation.getArgument(0)
                    );

                    if (content == null) {
                        throw new IllegalStateException(
                                "Backup file not found"
                        );
                    }

                    return content.clone();
                });

        // Mock streaming SHA-256 calculation.
        when(cloudStorage.calculateSHA256(anyString()))
                .thenAnswer(invocation -> {

                    String storageId = invocation.getArgument(0);

                    byte[] content = primaryStorage.get(storageId);

                    if (content == null) {
                        throw new IllegalStateException(
                                "Original file not found"
                        );
                    }

                    MessageDigest digest =
                            MessageDigest.getInstance("SHA-256");

                    return HexFormat.of().formatHex(
                            digest.digest(content)
                    );
                });

        doAnswer(invocation -> {

            String id = invocation.getArgument(0);
            byte[] content = invocation.getArgument(1);

            primaryStorage.put(id, content.clone());

            return null;

        }).when(cloudStorage).uploadFile(
                anyString(),
                any(byte[].class),
                anyString()
        );

        doAnswer(invocation -> {

            String originalId = invocation.getArgument(0);
            String backupId = invocation.getArgument(1);

            byte[] content = primaryStorage.get(originalId);

            if (content == null) {
                throw new IllegalStateException(
                        "Original file not found"
                );
            }

            backupStorage.put(backupId, content.clone());

            return null;

        }).when(cloudStorage).backupFile(
                anyString(),
                anyString()
        );

        doAnswer(invocation -> {

            String originalId = invocation.getArgument(0);
            String backupId = invocation.getArgument(1);

            byte[] content = backupStorage.get(backupId);

            if (content == null) {
                throw new IllegalStateException(
                        "Backup file not found"
                );
            }

            primaryStorage.put(originalId, content.clone());

            return null;

        }).when(cloudStorage).restoreFile(
                anyString(),
                anyString()
        );

        doAnswer(invocation -> {

            primaryStorage.remove(invocation.getArgument(0));

            return null;

        }).when(cloudStorage).deleteFile(anyString());

        doAnswer(invocation -> {

            backupStorage.remove(invocation.getArgument(0));

            return null;

        }).when(cloudStorage).deleteBackup(anyString());
    }

    @Test
    void shouldRestoreDeletedFileFromBackup() throws Exception {

        String storageId = null;

        try {

            byte[] content =
                    "CLOUDVAULT DISASTER RECOVERY TEST".getBytes();

            MockMultipartFile testFile =
                    new MockMultipartFile(
                            "file",
                            "recovery-test.txt",
                            "text/plain",
                            content
                    );

            storageId = storageService.storeFile(testFile);

            String originalHash =
                    storageService.calculateSHA256(storageId);

            BackupMetadata backup =
                    backupService.createBackup(
                            storageId,
                            originalHash
                    );

            assertNotNull(backup);

            Map<String, Object> verification =
                    backupService.verifyBackup(storageId);

            assertEquals(
                    "VERIFIED",
                    verification.get("status")
            );

            storageService.deleteStoredFile(storageId);

            assertFalse(storageService.fileExists(storageId));

            Map<String, Object> restoration =
                    backupService.restoreFile(storageId);

            assertEquals(
                    "RESTORED",
                    restoration.get("status")
            );

            String restoredHash =
                    storageService.calculateSHA256(storageId);

            assertEquals(originalHash, restoredHash);

            assertTrue(storageService.fileExists(storageId));

        } finally {

            if (storageId != null) {

                backupService.deleteBackupForOriginal(storageId);

                storageService.deleteStoredFile(storageId);
            }
        }
    }
}