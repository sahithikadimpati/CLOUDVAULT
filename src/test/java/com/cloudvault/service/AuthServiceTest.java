package com.cloudvault.service;

import com.cloudvault.dto.AuthTokenResponse;
import com.cloudvault.entity.RefreshToken;
import com.cloudvault.entity.UserAccount;
import com.cloudvault.entity.UserRole;
import com.cloudvault.repository.UserAccountRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserAccountRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtTokenService jwtTokenService;

    @Mock
    private RefreshTokenService refreshTokenService;

    private AuthService authService;

    private UserAccount user;

    @BeforeEach
    void setUp() {

        authService = new AuthService(
                userRepository,
                passwordEncoder,
                jwtTokenService,
                refreshTokenService,
                Duration.ofMinutes(15)
        );

        user = new UserAccount();
        user.setUsername("usera");
        user.setPasswordHash("encoded-password");
        user.setRole(UserRole.USER);
        user.setEnabled(true);
    }

    @Test
    void shouldLoginSuccessfully() {

        when(userRepository.findByUsernameIgnoreCase("usera"))
                .thenReturn(Optional.of(user));

        when(passwordEncoder.matches("Password123", "encoded-password"))
                .thenReturn(true);

        when(jwtTokenService.generateAccessToken(user))
                .thenReturn("access-token");

        RefreshToken refreshToken = mock(RefreshToken.class);

        Instant expiry = Instant.now().plus(Duration.ofDays(30));

        when(refreshToken.getExpiresAt()).thenReturn(expiry);

        when(refreshTokenService.createRefreshToken(user))
                .thenReturn(
                        new RefreshTokenService.RefreshTokenResult(
                                "refresh-token",
                                refreshToken
                        )
                );

        AuthTokenResponse response =
                authService.login("UserA", "Password123");

        assertEquals("access-token", response.accessToken());
        assertEquals("refresh-token", response.refreshToken());
        assertEquals("Bearer", response.tokenType());
        assertEquals("usera", response.username());
        assertEquals("USER", response.role());
        assertEquals(900, response.expiresIn());

        verify(refreshTokenService).createRefreshToken(user);
    }

    @Test
    void shouldRejectIncorrectPassword() {

        when(userRepository.findByUsernameIgnoreCase("usera"))
                .thenReturn(Optional.of(user));

        when(passwordEncoder.matches("WrongPassword", "encoded-password"))
                .thenReturn(false);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> authService.login("usera", "WrongPassword")
        );

        assertEquals(
                HttpStatus.UNAUTHORIZED,
                exception.getStatusCode()
        );

        verifyNoInteractions(jwtTokenService, refreshTokenService);
    }

    @Test
    void shouldRejectDisabledAccount() {

        user.setEnabled(false);

        when(userRepository.findByUsernameIgnoreCase("usera"))
                .thenReturn(Optional.of(user));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> authService.login("usera", "Password123")
        );

        assertEquals(
                HttpStatus.UNAUTHORIZED,
                exception.getStatusCode()
        );

        verifyNoInteractions(jwtTokenService, refreshTokenService);
    }

    @Test
    void shouldRejectUnknownUsername() {

        when(userRepository.findByUsernameIgnoreCase("unknown"))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> authService.login("unknown", "Password123")
        );

        assertEquals(
                HttpStatus.UNAUTHORIZED,
                exception.getStatusCode()
        );
    }

    @Test
    void shouldLogoutSuccessfully() {

        authService.logout("refresh-token");

        verify(refreshTokenService)
                .revokeRefreshToken("refresh-token");
    }
}