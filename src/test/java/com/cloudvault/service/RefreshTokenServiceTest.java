package com.cloudvault.service;

import com.cloudvault.entity.RefreshToken;
import com.cloudvault.entity.UserAccount;
import com.cloudvault.repository.RefreshTokenRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RefreshTokenServiceTest {

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    private RefreshTokenService refreshTokenService;

    private UserAccount user;

    @BeforeEach
    void setUp() {
        refreshTokenService = new RefreshTokenService(
                refreshTokenRepository,
                Duration.ofDays(30)
        );

        user = new UserAccount();
        user.setUsername("usera");
        user.setEnabled(true);
    }

    @Test
    void shouldCreateRefreshTokenSuccessfully() {

        when(refreshTokenRepository.save(any(RefreshToken.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        RefreshTokenService.RefreshTokenResult result =
                refreshTokenService.createRefreshToken(user);

        assertNotNull(result);
        assertNotNull(result.rawToken());
        assertFalse(result.rawToken().isBlank());

        assertNotNull(result.entity());
        assertEquals(user, result.entity().getUser());

        assertNotNull(result.entity().getFamilyId());
        assertNotNull(result.entity().getTokenHash());
        assertEquals(64, result.entity().getTokenHash().length());

        assertTrue(result.entity().getExpiresAt().isAfter(Instant.now()));

        verify(refreshTokenRepository).save(any(RefreshToken.class));
    }

    @Test
    void shouldRotateRefreshTokenSuccessfully() {

        String rawToken = "existing-refresh-token";

        RefreshToken existingToken = createExistingToken(
                rawToken,
                UUID.randomUUID(),
                Instant.now().plus(Duration.ofDays(10))
        );

        when(refreshTokenRepository.findByTokenHashForUpdate(hash(rawToken)))
                .thenReturn(Optional.of(existingToken));

        when(refreshTokenRepository.save(any(RefreshToken.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        RefreshTokenService.RefreshTokenResult result =
                refreshTokenService.rotateRefreshToken(rawToken);

        assertNotNull(result);
        assertNotNull(result.rawToken());
        assertNotEquals(rawToken, result.rawToken());

        assertEquals(existingToken.getFamilyId(), result.entity().getFamilyId());
        assertNotNull(existingToken.getRevokedAt());

        assertEquals(
                result.entity().getTokenHash(),
                existingToken.getReplacedByTokenHash()
        );

        assertNotNull(result.entity().getExpiresAt());

        verify(refreshTokenRepository).findByTokenHashForUpdate(hash(rawToken));
        verify(refreshTokenRepository, atLeastOnce())
                .save(any(RefreshToken.class));
    }

    @Test
    void shouldRejectExpiredRefreshToken() {

        String rawToken = "expired-refresh-token";

        RefreshToken expiredToken = createExistingToken(
                rawToken,
                UUID.randomUUID(),
                Instant.now().minus(Duration.ofDays(1))
        );

        when(refreshTokenRepository.findByTokenHashForUpdate(hash(rawToken)))
                .thenReturn(Optional.of(expiredToken));

        assertThrows(
                ResponseStatusException.class,
                () -> refreshTokenService.rotateRefreshToken(rawToken)
        );

        // The service marks the entity revoked.
        // JPA transaction dirty checking persists this change.
        assertNotNull(expiredToken.getRevokedAt());

        verify(refreshTokenRepository)
                .findByTokenHashForUpdate(hash(rawToken));

        verify(refreshTokenRepository, never())
                .save(any(RefreshToken.class));
    }

    @Test
    void shouldRejectUnknownRefreshToken() {

        String rawToken = "unknown-refresh-token";

        when(refreshTokenRepository.findByTokenHashForUpdate(hash(rawToken)))
                .thenReturn(Optional.empty());

        assertThrows(
                ResponseStatusException.class,
                () -> refreshTokenService.rotateRefreshToken(rawToken)
        );

        verify(refreshTokenRepository, never())
                .save(any(RefreshToken.class));
    }

    @Test
    void shouldRevokeEntireFamilyWhenRevokedTokenIsReused() {

        String rawToken = "reused-refresh-token";

        UUID familyId = UUID.randomUUID();

        RefreshToken reusedToken = createExistingToken(
                rawToken,
                familyId,
                Instant.now().plus(Duration.ofDays(10))
        );

        reusedToken.setRevokedAt(Instant.now().minusSeconds(60));

        RefreshToken familyToken = createExistingToken(
                "another-family-token",
                familyId,
                Instant.now().plus(Duration.ofDays(20))
        );

        when(refreshTokenRepository.findByTokenHashForUpdate(hash(rawToken)))
                .thenReturn(Optional.of(reusedToken));

        when(refreshTokenRepository.findAllByFamilyId(familyId))
                .thenReturn(List.of(reusedToken, familyToken));

        assertThrows(
                ResponseStatusException.class,
                () -> refreshTokenService.rotateRefreshToken(rawToken)
        );

        assertNotNull(familyToken.getRevokedAt());

        verify(refreshTokenRepository).findAllByFamilyId(familyId);
        verify(refreshTokenRepository).saveAll(any());
    }

    @Test
    void shouldRevokeRefreshTokenSuccessfully() {

        String rawToken = "logout-refresh-token";

        RefreshToken token = createExistingToken(
                rawToken,
                UUID.randomUUID(),
                Instant.now().plus(Duration.ofDays(10))
        );

        when(refreshTokenRepository.findByTokenHashForUpdate(hash(rawToken)))
                .thenReturn(Optional.of(token));

        refreshTokenService.revokeRefreshToken(rawToken);

        assertNotNull(token.getRevokedAt());

        verify(refreshTokenRepository)
                .findByTokenHashForUpdate(hash(rawToken));

        verify(refreshTokenRepository).save(token);
    }

    private RefreshToken createExistingToken(
            String rawToken,
            UUID familyId,
            Instant expiresAt
    ) {

        RefreshToken token = new RefreshToken();

        token.setTokenHash(hash(rawToken));
        token.setUser(user);
        token.setFamilyId(familyId);
        token.setExpiresAt(expiresAt);

        return token;
    }

    private String hash(String token) {

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    token.getBytes(StandardCharsets.UTF_8)
            );

            return HexFormat.of().formatHex(hash);

        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }
}