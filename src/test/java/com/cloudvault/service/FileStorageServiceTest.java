package com.cloudvault.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FileStorageServiceTest {

    @Mock
    private B2ObjectStorageService cloudStorage;

    @InjectMocks
    private FileStorageService fileStorageService;

    @Test
    void shouldRejectEmptyFile() {

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "empty.txt",
                "text/plain",
                new byte[0]
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> fileStorageService.storeFile(file)
        );

        verifyNoInteractions(cloudStorage);
    }

    @Test
    void shouldRejectInvalidFilename() {

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "../secret.txt",
                "text/plain",
                "test content".getBytes()
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> fileStorageService.storeFile(file)
        );

        verifyNoInteractions(cloudStorage);
    }

    @Test
    void shouldRejectFileLargerThan20MB() {

        byte[] largeContent = new byte[20 * 1024 * 1024 + 1];

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "large.txt",
                "text/plain",
                largeContent
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> fileStorageService.storeFile(file)
        );

        verifyNoInteractions(cloudStorage);
    }

    @Test
    void shouldUploadValidFile() throws Exception {

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "document.txt",
                "text/plain",
                "CLOUDVAULT test file".getBytes()
        );

        String storageId = fileStorageService.storeFile(file);

        assertNotNull(storageId);
        assertFalse(storageId.isBlank());

        verify(cloudStorage, times(1)).uploadFile(
                eq(storageId),
                any(byte[].class),
                eq("text/plain")
        );
    }
}