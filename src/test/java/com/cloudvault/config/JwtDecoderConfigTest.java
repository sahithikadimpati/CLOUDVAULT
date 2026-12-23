package com.cloudvault.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import com.nimbusds.jose.jwk.source.ImmutableSecret;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import java.time.Instant;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class JwtDecoderConfigTest {

    private JwtDecoderConfig config;
    private String validSecret;
    private String issuer = "CLOUDVAULT";
    private byte[] secretBytes;

    @BeforeEach
    void setUp() {

        config = new JwtDecoderConfig();

        secretBytes = new byte[32];

        for (int i = 0; i < secretBytes.length; i++) {
            secretBytes[i] = (byte) (i + 1);
        }

        validSecret = Base64.getEncoder()
                .encodeToString(secretBytes);
    }

    @Test
    void shouldAcceptValidJwt() {

        var decoder = config.jwtDecoder(validSecret, issuer);

        String token = generateToken(
                secretBytes,
                issuer,
                Instant.now().plusSeconds(900)
        );

        Jwt decodedJwt = decoder.decode(token);

        assertNotNull(decodedJwt);
        assertEquals(issuer, decodedJwt.getClaims().get("iss"));
        assertEquals("usera", decodedJwt.getSubject());
    }

    @Test
    void shouldRejectInvalidSignature() {

        var decoder = config.jwtDecoder(validSecret, issuer);

        byte[] wrongSecret = new byte[32];

        for (int i = 0; i < wrongSecret.length; i++) {
            wrongSecret[i] = (byte) (i + 2);
        }

        String token = generateToken(
                wrongSecret,
                issuer,
                Instant.now().plusSeconds(900)
        );

        assertThrows(
                JwtException.class,
                () -> decoder.decode(token)
        );
    }

    @Test
    void shouldRejectExpiredJwt() {

        var decoder = config.jwtDecoder(validSecret, issuer);

        String token = generateToken(
                secretBytes,
                issuer,
                Instant.now().minusSeconds(60)
        );

        assertThrows(
                JwtException.class,
                () -> decoder.decode(token)
        );
    }

    @Test
    void shouldRejectIncorrectIssuer() {

        var decoder = config.jwtDecoder(validSecret, issuer);

        String token = generateToken(
                secretBytes,
                "INVALID_ISSUER",
                Instant.now().plusSeconds(900)
        );

        assertThrows(
                JwtException.class,
                () -> decoder.decode(token)
        );
    }

    @Test
    void shouldRejectSecretShorterThan32Bytes() {

        byte[] shortSecret = new byte[16];

        String encodedSecret = Base64.getEncoder()
                .encodeToString(shortSecret);

        assertThrows(
                IllegalStateException.class,
                () -> config.jwtDecoder(encodedSecret, issuer)
        );
    }

    @Test
    void shouldRejectInvalidBase64Secret() {

        assertThrows(
                IllegalStateException.class,
                () -> config.jwtDecoder("not-valid-base64!!!", issuer)
        );
    }

    private String generateToken(
            byte[] signingSecret,
            String tokenIssuer,
            Instant expiration
    ) {

        SecretKey secretKey = new SecretKeySpec(
                signingSecret,
                "HmacSHA256"
        );

        JwtEncoder encoder = new NimbusJwtEncoder(
                new ImmutableSecret<>(secretKey)
        );

        Instant issuedAt = expiration.isBefore(Instant.now())
                ? expiration.minusSeconds(120)
                : Instant.now().minusSeconds(5);

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(tokenIssuer)
                .subject("usera")
                .issuedAt(issuedAt)
                .expiresAt(expiration)
                .claim("roles", java.util.List.of("USER"))
                .build();

        JwsHeader headers = JwsHeader.with(MacAlgorithm.HS256)
                .build();

        return encoder.encode(
                JwtEncoderParameters.from(headers, claims)
        ).getTokenValue();
    }
}