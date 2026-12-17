package com.cloudvault.controller;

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

        lenient().when(userAccountRepository.findByUsername("userB"))
                .thenReturn(Optional.of(user));

        lenient().when(user.getId())
                .thenReturn(userId);

        // User B does not own this file.
        lenient().when(fileMetadataRepository.findByStorageIdAndOwner_Id(
                storageId,
                userId
        )).thenReturn(Optional.empty());
    }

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
    void shouldBlockIntegrityVerificationOfAnotherUsersFile() throws Exception {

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

        verify(integrityService, never()).verifyFile(storageId);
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
    void shouldBlockVerificationOfAnotherUsersBackup() throws Exception {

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
    void shouldBlockRestoringAnotherUsersFile() throws Exception {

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

        when(userAccountRepository.findByUsername("admin"))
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
}