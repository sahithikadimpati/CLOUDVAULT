package com.cloudvault.controller;

import com.cloudvault.entity.FileMetadata;
import com.cloudvault.entity.UserAccount;

import com.cloudvault.repository.FileMetadataRepository;
import com.cloudvault.repository.UserAccountRepository;

import com.cloudvault.service.BackupService;
import com.cloudvault.service.FileIntegrityService;
import com.cloudvault.service.FileMetadataService;
import com.cloudvault.service.FileStorageService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FileControllerOwnershipTest {

    @Mock
    private FileStorageService storageService;

    @Mock
    private FileMetadataService metadataService;

    @Mock
    private FileIntegrityService integrityService;

    @Mock
    private BackupService backupService;

    @Mock
    private FileMetadataRepository fileMetadataRepository;

    @Mock
    private UserAccountRepository userAccountRepository;

    @Mock
    private Authentication authentication;

    @Mock
    private UserAccount user;

    @InjectMocks
    private FileController fileController;

    private final UUID userId = UUID.randomUUID();

    private final String storageId =
            "1b59138b-5903-4677-89c0-9f3cddf4b5a7";

    @BeforeEach
    void setUp() {

        lenient().when(authentication.getName())
                .thenReturn("userB");

        lenient().when(userAccountRepository.findByUsernameIgnoreCase("userB"))
                .thenReturn(Optional.of(user));

        lenient().when(user.getId())
                .thenReturn(userId);

        // User B does not own this file by default.
        lenient().when(fileMetadataRepository.findByStorageIdAndOwner_Id(
                storageId,
                userId
        )).thenReturn(Optional.empty());
    }

    // ==========================================
    // NEGATIVE OWNERSHIP TESTS
    // ==========================================

    @Test
    void shouldBlockDownloadingAnotherUsersFile() {

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> fileController.downloadFile(
                                storageId,
                                authentication
                        )
                );

        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );

        verify(storageService, never()).downloadFile(storageId);
    }

    @Test
    void shouldBlockIntegrityVerificationOfAnotherUsersFile()
            throws Exception {

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> fileController.verifyFile(
                                storageId,
                                authentication
                        )
                );

        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );

        verify(integrityService, never())
                .verifyFile(storageId, userId);
    }

    @Test
    void shouldBlockAccessToAnotherUsersBackupDetails() {

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> fileController.getBackupDetails(
                                storageId,
                                authentication
                        )
                );

        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );

        verify(backupService, never()).getBackupDetails(storageId);
    }

    @Test
    void shouldBlockVerificationOfAnotherUsersBackup()
            throws Exception {

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> fileController.verifyBackup(
                                storageId,
                                authentication
                        )
                );

        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );

        verify(backupService, never()).verifyBackup(storageId);
    }

    @Test
    void shouldBlockRestoringAnotherUsersFile()
            throws Exception {

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> fileController.restoreFile(
                                storageId,
                                authentication
                        )
                );

        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );

        verify(backupService, never()).restoreFile(storageId);
    }

    @Test
    void shouldRejectInMemoryAdminForFileOperations() {

        when(authentication.getName()).thenReturn("admin");

        when(userAccountRepository.findByUsernameIgnoreCase("admin"))
                .thenReturn(Optional.empty());

        ResponseStatusException exception =
                assertThrows(
                        ResponseStatusException.class,
                        () -> fileController.getAllFiles(authentication)
                );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );
    }

    // ==========================================
    // POSITIVE OWNERSHIP TESTS
    // ==========================================

    @Test
    void shouldAllowUserToListTheirOwnFiles() {

        List<FileMetadata> files =
                List.of(mock(FileMetadata.class));

        when(metadataService.getAllFiles(user))
                .thenReturn(files);

        var response =
                fileController.getAllFiles(authentication);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(files, response.getBody());

        verify(metadataService).getAllFiles(user);
    }

    @Test
    void shouldAllowUserToViewTheirOwnFileVersions() {

        String filename = "document.pdf";

        List<FileMetadata> versions =
                List.of(mock(FileMetadata.class));

        when(metadataService.getFileVersions(filename, user))
                .thenReturn(versions);

        var response =
                fileController.getFileVersions(
                        filename,
                        authentication
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(versions, response.getBody());

        verify(metadataService).getFileVersions(filename, user);
    }

    @Test
    void shouldAllowUserToDownloadTheirOwnFile()
            throws Exception {

        FileMetadata ownedFile = mock(FileMetadata.class);

        when(fileMetadataRepository.findByStorageIdAndOwner_Id(
                storageId,
                userId
        )).thenReturn(Optional.of(ownedFile));

        byte[] fileContent =
                "CloudVault test content".getBytes();

        when(storageService.fileExists(storageId))
                .thenReturn(true);

        when(storageService.downloadFile(storageId))
                .thenReturn(fileContent);

        var response =
                fileController.downloadFile(
                        storageId,
                        authentication
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());

        assertArrayEquals(
                fileContent,
                response.getBody().getInputStream().readAllBytes()
        );

        verify(storageService).downloadFile(storageId);
    }

    @Test
    void shouldAllowUserToAccessTheirOwnBackupDetails() {

        FileMetadata ownedFile = mock(FileMetadata.class);

        when(fileMetadataRepository.findByStorageIdAndOwner_Id(
                storageId,
                userId
        )).thenReturn(Optional.of(ownedFile));

        Map<String, Object> backupDetails =
                Map.of("status", "AVAILABLE");

        when(backupService.getBackupDetails(storageId))
                .thenReturn(backupDetails);

        var response =
                fileController.getBackupDetails(
                        storageId,
                        authentication
                );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(backupDetails, response.getBody());

        verify(backupService).getBackupDetails(storageId);
    }
}