package com.cloudvault;

import com.cloudvault.entity.BackupMetadata;
import com.cloudvault.service.BackupService;
import com.cloudvault.service.FileStorageService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class BackupRecoveryIntegrationTest {

    @Autowired
    private FileStorageService storageService;

    @Autowired
    private BackupService backupService;

    @Test
    void shouldRestoreDeletedFileFromBackup() throws Exception {

        String storageId = null;

        try {
            // 1. Create a sample file
            byte[] content =
                    "CLOUDVAULT DISASTER RECOVERY TEST"
                            .getBytes();

            MockMultipartFile testFile =
                    new MockMultipartFile(
                            "file",
                            "recovery-test.txt",
                            "text/plain",
                            content
                    );

            // 2. Store original file
            storageId = storageService.storeFile(testFile);

            // 3. Calculate original checksum
            String originalHash =
                    storageService.calculateSHA256(storageId);

            // 4. Create backup
            BackupMetadata backup =
                    backupService.createBackup(
                            storageId,
                            originalHash
                    );

            assertNotNull(backup);

            // 5. Verify backup integrity
            Map<String, Object> verification =
                    backupService.verifyBackup(storageId);

            assertEquals(
                    "VERIFIED",
                    verification.get("status")
            );

            // 6. Simulate original file deletion
            storageService.deleteStoredFile(storageId);

            assertFalse(storageService.fileExists(storageId));

            // 7. Restore deleted file
            Map<String, Object> restoration =
                    backupService.restoreFile(storageId);

            assertEquals(
                    "RESTORED",
                    restoration.get("status")
            );

            // 8. Verify restored checksum
            String restoredHash =
                    storageService.calculateSHA256(storageId);

            assertEquals(originalHash, restoredHash);

            // 9. Verify restored file exists
            assertTrue(storageService.fileExists(storageId));

        } finally {

            // 10. Clean up test data
            if (storageId != null) {

                backupService.deleteBackupForOriginal(storageId);

                storageService.deleteStoredFile(storageId);
            }
        }
    }
}