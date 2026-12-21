package com.cloudvault;

import com.cloudvault.entity.FileMetadata;
import com.cloudvault.entity.UserAccount;
import com.cloudvault.entity.UserRole;

import com.cloudvault.repository.BackupMetadataRepository;
import com.cloudvault.repository.FileMetadataRepository;
import com.cloudvault.repository.UserAccountRepository;

import com.cloudvault.service.B2ObjectStorageService;
import com.cloudvault.service.FileMetadataService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class FileMetadataConcurrencyIntegrationTest {

    @Autowired
    private FileMetadataService metadataService;

    @Autowired
    private FileMetadataRepository fileRepository;

    @Autowired
    private UserAccountRepository userRepository;

    @Autowired
    private BackupMetadataRepository backupRepository;

    @MockitoBean
    private B2ObjectStorageService cloudStorage;

    private UserAccount userA;
    private UserAccount userB;

    @BeforeEach
    void setUp() {

        backupRepository.deleteAll();
        fileRepository.deleteAll();
        userRepository.deleteAll();

        userA = createUser("concurrentUserA");
        userB = createUser("concurrentUserB");
    }

    private UserAccount createUser(String username) {

        UserAccount user = new UserAccount();

        user.setUsername(username);
        user.setEmail(username + "@cloudvault.test");
        user.setPasswordHash("test-password-hash");
        user.setRole(UserRole.USER);
        user.setEnabled(true);

        return userRepository.saveAndFlush(user);
    }

    // TEST 1: CONCURRENT UPLOADS MUST RECEIVE UNIQUE VERSIONS

    @Test
    void shouldGenerateUniqueSequentialVersionsForConcurrentUploads()
            throws Exception {

        int numberOfUploads = 10;

        ExecutorService executor =
                Executors.newFixedThreadPool(numberOfUploads);

        CountDownLatch ready =
                new CountDownLatch(numberOfUploads);

        CountDownLatch start =
                new CountDownLatch(1);

        List<Future<FileMetadata>> futures = new ArrayList<>();

        try {

            for (int i = 0; i < numberOfUploads; i++) {

                final int uploadNumber = i;

                Future<FileMetadata> future = executor.submit(() -> {

                    ready.countDown();

                    if (!start.await(10, TimeUnit.SECONDS)) {
                        throw new IllegalStateException(
                                "Concurrent upload start timed out"
                        );
                    }

                    return metadataService.saveNewVersion(
                            "report.txt",
                            "concurrent-storage-" + uploadNumber,
                            "text/plain",
                            1024L,
                            "test-sha256-" + uploadNumber,
                            userA
                    );
                });

                futures.add(future);
            }

            assertTrue(
                    ready.await(10, TimeUnit.SECONDS),
                    "Not all upload threads became ready"
            );

            start.countDown();

            List<Integer> generatedVersions = new ArrayList<>();

            for (Future<FileMetadata> future : futures) {

                FileMetadata metadata =
                        future.get(30, TimeUnit.SECONDS);

                generatedVersions.add(
                        metadata.getVersionNumber()
                );
            }

            Collections.sort(generatedVersions);

            List<Integer> expectedVersions =
                    IntStream.rangeClosed(1, numberOfUploads)
                            .boxed()
                            .toList();

            assertEquals(
                    expectedVersions,
                    generatedVersions,
                    "Concurrent uploads must receive unique sequential versions"
            );

            List<FileMetadata> savedVersions =
                    fileRepository.findVersionsByFilenameAndOwnerId(
                            "report.txt",
                            userA.getId()
                    );

            assertEquals(
                    numberOfUploads,
                    savedVersions.size(),
                    "All uploaded versions must be persisted"
            );

        } finally {

            start.countDown();
            executor.shutdownNow();

            assertTrue(
                    executor.awaitTermination(10, TimeUnit.SECONDS),
                    "Executor did not terminate"
            );
        }
    }

    // TEST 2: DIFFERENT USERS MUST HAVE INDEPENDENT VERSION HISTORIES

    @Test
    void shouldMaintainIndependentVersionsForDifferentUsers() {

        FileMetadata userAFirst =
                metadataService.saveNewVersion(
                        "report.txt",
                        "user-a-storage-1",
                        "text/plain",
                        100L,
                        "hash-a1",
                        userA
                );

        FileMetadata userBFirst =
                metadataService.saveNewVersion(
                        "report.txt",
                        "user-b-storage-1",
                        "text/plain",
                        100L,
                        "hash-b1",
                        userB
                );

        FileMetadata userASecond =
                metadataService.saveNewVersion(
                        "report.txt",
                        "user-a-storage-2",
                        "text/plain",
                        200L,
                        "hash-a2",
                        userA
                );

        assertEquals(1, userAFirst.getVersionNumber());
        assertEquals(1, userBFirst.getVersionNumber());
        assertEquals(2, userASecond.getVersionNumber());

        assertEquals(
                2,
                fileRepository.findVersionsByFilenameAndOwnerId(
                        "report.txt",
                        userA.getId()
                ).size()
        );

        assertEquals(
                1,
                fileRepository.findVersionsByFilenameAndOwnerId(
                        "report.txt",
                        userB.getId()
                ).size()
        );
    }

    // TEST 3: DATABASE MUST REJECT DUPLICATE FILE VERSIONS

    @Test
    void shouldRejectDuplicateFileVersionAtDatabaseLevel() {

        FileMetadata firstFile = new FileMetadata(
                "report.txt",
                "database-storage-1",
                "text/plain",
                1024L,
                "hash-database-1",
                1
        );

        firstFile.setOwner(userA);

        fileRepository.saveAndFlush(firstFile);

        FileMetadata duplicateFile = new FileMetadata(
                "report.txt",
                "database-storage-2",
                "text/plain",
                2048L,
                "hash-database-2",
                1
        );

        duplicateFile.setOwner(userA);

        assertThrows(
                DataIntegrityViolationException.class,
                () -> fileRepository.saveAndFlush(duplicateFile),
                "Database must reject duplicate versions for the same user and filename"
        );
    }
}