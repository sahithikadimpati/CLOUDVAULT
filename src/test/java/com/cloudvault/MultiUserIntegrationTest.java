package com.cloudvault;

import com.cloudvault.repository.BackupMetadataRepository;
import com.cloudvault.repository.FileMetadataRepository;
import com.cloudvault.repository.UserAccountRepository;
import com.cloudvault.service.B2ObjectStorageService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MultiUserIntegrationTest {

    private static final String USER_A = "userA";
    private static final String USER_B = "userB";
    private static final String PASSWORD = "StrongPass123!";

    private static final byte[] FILE_CONTENT =
            "CLOUDVAULT multi-user integration test".getBytes();

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserAccountRepository userRepository;

    @Autowired
    private FileMetadataRepository fileRepository;

    @Autowired
    private BackupMetadataRepository backupRepository;

    @MockitoBean
    private B2ObjectStorageService cloudStorage;

    @BeforeEach
    void setUp() throws Exception {

        backupRepository.deleteAll();
        fileRepository.deleteAll();
        userRepository.deleteAll();

        when(cloudStorage.fileExists(anyString()))
                .thenReturn(true);

        when(cloudStorage.backupFileExists(anyString()))
                .thenReturn(true);

        when(cloudStorage.downloadFile(anyString()))
                .thenReturn(FILE_CONTENT);

        when(cloudStorage.downloadBackupFile(anyString()))
                .thenReturn(FILE_CONTENT);

        MessageDigest digest = MessageDigest.getInstance("SHA-256");

        String expectedHash = HexFormat.of().formatHex(
                digest.digest(FILE_CONTENT)
        );

        when(cloudStorage.calculateSHA256(anyString()))
                .thenReturn(expectedHash);
    }

    // REGISTER USER

    private void registerUser(String username) throws Exception {

        String request = """
                {
                    "username": "%s",
                    "email": "%s@cloudvault.test",
                    "password": "%s"
                }
                """.formatted(username, username, PASSWORD);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(request))
                .andExpect(status().isCreated());
    }

    // UPLOAD FILE

    private String uploadFile(String username) throws Exception {

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "report.txt",
                "text/plain",
                FILE_CONTENT
        );

        MvcResult result = mockMvc.perform(
                        multipart("/api/files/upload")
                                .file(file)
                                .with(httpBasic(username, PASSWORD))
                                .with(csrf())
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.storageId").exists())
                .andExpect(jsonPath("$.backupStatus").value("AVAILABLE"))
                .andReturn();

        String response = result.getResponse().getContentAsString();

        Matcher matcher = Pattern.compile(
                "\"storageId\"\\s*:\\s*\"([^\"]+)\""
        ).matcher(response);

        if (!matcher.find()) {
            throw new AssertionError(
                    "Storage ID missing from upload response: " + response
            );
        }

        return matcher.group(1);
    }

    // TEST 1: REGISTER TWO USERS

    @Test
    void shouldRegisterTwoDifferentUsers() throws Exception {

        registerUser(USER_A);
        registerUser(USER_B);

        assertTrue(
                userRepository.existsByUsernameIgnoreCase(USER_A)
        );

        assertTrue(
                userRepository.existsByUsernameIgnoreCase(USER_B)
        );

        assertEquals(2, userRepository.count());
    }

    // TEST 2: USER A CAN UPLOAD AND VIEW OWN FILE

    @Test
    void shouldAllowUserToUploadAndViewOwnFile() throws Exception {

        registerUser(USER_A);

        String storageId = uploadFile(USER_A);

        mockMvc.perform(get("/api/files")
                        .with(httpBasic(USER_A, PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].storageId").value(storageId));

        var user = userRepository.findByUsernameIgnoreCase(USER_A)
                .orElseThrow(() ->
                        new AssertionError("Registered user A was not found")
                );

        assertTrue(
                fileRepository.findByStorageIdAndOwner_Id(
                        storageId,
                        user.getId()
                ).isPresent()
        );
    }

    // TEST 3: USER B CANNOT SEE USER A'S FILES

    @Test
    void shouldPreventUserBFromSeeingUserAFiles() throws Exception {

        registerUser(USER_A);
        registerUser(USER_B);

        uploadFile(USER_A);

        mockMvc.perform(get("/api/files")
                        .with(httpBasic(USER_B, PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    // TEST 4: USER B CANNOT DOWNLOAD USER A'S FILE

    @Test
    void shouldPreventUserBFromDownloadingUserAFiles() throws Exception {

        registerUser(USER_A);
        registerUser(USER_B);

        String storageId = uploadFile(USER_A);

        mockMvc.perform(get("/api/files/" + storageId)
                        .with(httpBasic(USER_B, PASSWORD)))
                .andExpect(status().isNotFound());
    }

    // TEST 5: USER A CAN DOWNLOAD OWN FILE

    @Test
    void shouldAllowUserAToDownloadOwnFile() throws Exception {

        registerUser(USER_A);

        String storageId = uploadFile(USER_A);

        mockMvc.perform(get("/api/files/" + storageId)
                        .with(httpBasic(USER_A, PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(content().bytes(FILE_CONTENT));
    }

    // TEST 6: UNAUTHENTICATED ACCESS IS REJECTED

    @Test
    void shouldRejectUnauthenticatedFileAccess() throws Exception {

        mockMvc.perform(get("/api/files"))
                .andExpect(status().isUnauthorized());
    }

    // TEST 7: USER B CANNOT VERIFY USER A'S FILE

    @Test
    void shouldPreventUserBFromVerifyingUserAFiles() throws Exception {

        registerUser(USER_A);
        registerUser(USER_B);

        String storageId = uploadFile(USER_A);

        mockMvc.perform(get("/api/files/" + storageId + "/verify")
                        .with(httpBasic(USER_B, PASSWORD)))
                .andExpect(status().isNotFound());
    }

    // TEST 8: USER B CANNOT ACCESS USER A'S BACKUP

    @Test
    void shouldPreventUserBFromAccessingUserABackup() throws Exception {

        registerUser(USER_A);
        registerUser(USER_B);

        String storageId = uploadFile(USER_A);

        mockMvc.perform(get("/api/files/" + storageId + "/backup")
                        .with(httpBasic(USER_B, PASSWORD)))
                .andExpect(status().isNotFound());
    }
}