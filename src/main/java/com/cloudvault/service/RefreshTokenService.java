package com.cloudvault.service;

import com.cloudvault.entity.RefreshToken;
import com.cloudvault.entity.UserAccount;
import com.cloudvault.repository.RefreshTokenRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

@Service
public class RefreshTokenService {

    private final RefreshTokenRepository refreshTokenRepository;
    private final Duration refreshTokenTtl;
    private final SecureRandom secureRandom = new SecureRandom();

    public RefreshTokenService(
            RefreshTokenRepository refreshTokenRepository,
            @Value("${cloudvault.jwt.refresh-token-ttl}")
            Duration refreshTokenTtl
    ) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.refreshTokenTtl = refreshTokenTtl;
    }

    @Transactional
    public RefreshTokenResult createRefreshToken(UserAccount user) {

        return createToken(user, UUID.randomUUID());
    }

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public RefreshTokenResult rotateRefreshToken(String rawToken) {

        if (rawToken == null || rawToken.isBlank()) {
            throw unauthorized();
        }

        String tokenHash = hashToken(rawToken);

        RefreshToken oldToken = refreshTokenRepository
                .findByTokenHashForUpdate(tokenHash)
                .orElseThrow(this::unauthorized);

        Instant now = Instant.now();

        // Detect reuse of an already-revoked token.
        if (oldToken.getRevokedAt() != null) {

            revokeFamily(oldToken.getFamilyId(), now);

            throw unauthorized();
        }

        // Reject expired tokens.
        if (!oldToken.getExpiresAt().isAfter(now)) {

            oldToken.setRevokedAt(now);

            throw unauthorized();
        }

        UserAccount user = oldToken.getUser();

        if (!user.isEnabled()) {

            oldToken.setRevokedAt(now);

            throw unauthorized();
        }

        // Generate the replacement token.
        RefreshTokenResult replacement =
                createToken(user, oldToken.getFamilyId());

        // Revoke the previous token.
        oldToken.setRevokedAt(now);

        oldToken.setReplacedByTokenHash(
                replacement.entity().getTokenHash()
        );

        refreshTokenRepository.save(oldToken);

        return replacement;
    }

    @Transactional
    public void revokeRefreshToken(String rawToken) {

        if (rawToken == null || rawToken.isBlank()) {
            return;
        }

        refreshTokenRepository
                .findByTokenHashForUpdate(hashToken(rawToken))
                .ifPresent(token -> {

                    if (token.getRevokedAt() == null) {
                        token.setRevokedAt(Instant.now());
                        refreshTokenRepository.save(token);
                    }
                });
    }

    private RefreshTokenResult createToken(
            UserAccount user,
            UUID familyId
    ) {

        String rawToken = generateSecureToken();

        RefreshToken token = new RefreshToken();

        token.setTokenHash(hashToken(rawToken));
        token.setUser(user);
        token.setFamilyId(familyId);
        token.setExpiresAt(Instant.now().plus(refreshTokenTtl));

        refreshTokenRepository.save(token);

        return new RefreshTokenResult(rawToken, token);
    }

    private void revokeFamily(UUID familyId, Instant revokedAt) {

        List<RefreshToken> familyTokens =
                refreshTokenRepository.findAllByFamilyId(familyId);

        for (RefreshToken token : familyTokens) {

            if (token.getRevokedAt() == null) {
                token.setRevokedAt(revokedAt);
            }
        }

        refreshTokenRepository.saveAll(familyTokens);
    }

    public String generateSecureToken() {

        byte[] bytes = new byte[64];

        secureRandom.nextBytes(bytes);

        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(bytes);
    }

    public String hashToken(String rawToken) {

        try {
            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    rawToken.getBytes(StandardCharsets.UTF_8)
            );

            return java.util.HexFormat.of().formatHex(hash);

        } catch (Exception exception) {

            throw new IllegalStateException(
                    "Unable to hash refresh token",
                    exception
            );
        }
    }

    private ResponseStatusException unauthorized() {

        return new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Invalid or expired refresh token"
        );
    }

    public record RefreshTokenResult(
            String rawToken,
            RefreshToken entity
    ) {
    }
}