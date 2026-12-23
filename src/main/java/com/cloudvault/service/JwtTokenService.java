package com.cloudvault.service;

import com.cloudvault.entity.UserAccount;

import com.nimbusds.jose.jwk.source.ImmutableSecret;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import java.time.Instant;
import java.time.Duration;
import java.util.Base64;
import java.util.List;

@Service
public class JwtTokenService {

    private final JwtEncoder jwtEncoder;
    private final String issuer;
    private final Duration accessTokenTtl;

    public JwtTokenService(
            @Value("${cloudvault.jwt.secret}") String secret,
            @Value("${cloudvault.jwt.issuer}") String issuer,
            @Value("${cloudvault.jwt.access-token-ttl}") Duration accessTokenTtl
    ) {
        byte[] secretBytes;

        try {
            secretBytes = Base64.getDecoder().decode(secret);
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException(
                    "CLOUDVAULT_JWT_SECRET must be valid Base64",
                    exception
            );
        }

        if (secretBytes.length < 32) {
            throw new IllegalStateException(
                    "CLOUDVAULT_JWT_SECRET must contain at least 32 bytes"
            );
        }

        SecretKey secretKey = new SecretKeySpec(secretBytes, "HmacSHA256");

        this.jwtEncoder = new NimbusJwtEncoder(
                new ImmutableSecret<>(secretKey)
        );

        this.issuer = issuer;
        this.accessTokenTtl = accessTokenTtl;
    }

    public String generateAccessToken(UserAccount user) {

        Instant now = Instant.now();

        List<String> roles = List.of(user.getRole().name());

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject(user.getUsername())
                .issuedAt(now)
                .expiresAt(now.plus(accessTokenTtl))
                .claim("roles", roles)
                .build();

        return jwtEncoder.encode(
                JwtEncoderParameters.from(
                        org.springframework.security.oauth2.jwt.JwsHeader
                                .with(MacAlgorithm.HS256)
                                .build(),
                        claims
                )
        ).getTokenValue();
    }
}