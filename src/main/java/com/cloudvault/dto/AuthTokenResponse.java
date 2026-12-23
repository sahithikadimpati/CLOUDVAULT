package com.cloudvault.dto;

import java.time.Instant;

public record AuthTokenResponse(

        String accessToken,

        String refreshToken,

        String tokenType,

        long expiresIn,

        Instant refreshTokenExpiresAt,

        String username,

        String role

) {
}