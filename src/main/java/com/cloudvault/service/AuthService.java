package com.cloudvault.service;

import com.cloudvault.dto.AuthTokenResponse;
import com.cloudvault.entity.RefreshToken;
import com.cloudvault.entity.UserAccount;
import com.cloudvault.repository.UserAccountRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.Locale;

@Service
public class AuthService {

    private final UserAccountRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;
    private final RefreshTokenService refreshTokenService;
    private final Duration accessTokenTtl;

    public AuthService(
            UserAccountRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenService jwtTokenService,
            RefreshTokenService refreshTokenService,
            @Value("${cloudvault.jwt.access-token-ttl}")
            Duration accessTokenTtl
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenService = jwtTokenService;
        this.refreshTokenService = refreshTokenService;
        this.accessTokenTtl = accessTokenTtl;
    }

    @Transactional
    public AuthTokenResponse login(String username, String password) {

        String normalizedUsername = username.trim()
                .toLowerCase(Locale.ROOT);

        UserAccount user = userRepository
                .findByUsernameIgnoreCase(normalizedUsername)
                .orElseThrow(this::invalidCredentials);

        if (!user.isEnabled()
                || !passwordEncoder.matches(password, user.getPasswordHash())) {
            throw invalidCredentials();
        }

        String accessToken =
                jwtTokenService.generateAccessToken(user);

        RefreshTokenService.RefreshTokenResult refreshResult =
                refreshTokenService.createRefreshToken(user);

        return buildResponse(
                user,
                accessToken,
                refreshResult.rawToken(),
                refreshResult.entity().getExpiresAt()
        );
    }

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public AuthTokenResponse refresh(String rawRefreshToken) {

        RefreshTokenService.RefreshTokenResult result =
                refreshTokenService.rotateRefreshToken(rawRefreshToken);

        RefreshToken replacement = result.entity();

        UserAccount user = replacement.getUser();

        String accessToken =
                jwtTokenService.generateAccessToken(user);

        return buildResponse(
                user,
                accessToken,
                result.rawToken(),
                replacement.getExpiresAt()
        );
    }

    public void logout(String rawRefreshToken) {

        refreshTokenService.revokeRefreshToken(rawRefreshToken);
    }

    private AuthTokenResponse buildResponse(
            UserAccount user,
            String accessToken,
            String refreshToken,
            Instant refreshExpiresAt
    ) {

        return new AuthTokenResponse(
                accessToken,
                refreshToken,
                "Bearer",
                accessTokenTtl.toSeconds(),
                refreshExpiresAt,
                user.getUsername(),
                user.getRole().name()
        );
    }

    private ResponseStatusException invalidCredentials() {

        return new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Invalid username or password"
        );
    }
}