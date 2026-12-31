package io.github.niceleeman.scalelab.auth.infra.jwt;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import io.github.niceleeman.scalelab.auth.domain.TokenType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.authentication.BadCredentialsException;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtTokenProviderTest {

    private static final Long USER_ID = 7L;
    private static final byte[] SECRET = "0123456789abcdef".repeat(4).getBytes(StandardCharsets.UTF_8);
    private static final byte[] OTHER_SECRET = "fedcba9876543210".repeat(4).getBytes(StandardCharsets.UTF_8);

    private JwtTokenProvider jwtTokenProvider;

    @BeforeEach
    void setUp() throws JOSEException {
        jwtTokenProvider = new JwtTokenProvider(Base64.getEncoder().encodeToString(SECRET));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t\n"})
    @DisplayName("시크릿 키가 없거나 공백이면 생성에 실패한다")
    void rejectsMissingSecret(String secret) {
        IllegalStateException exception = assertThrows(
                IllegalStateException.class, () -> new JwtTokenProvider(secret)
        );

        assertEquals("auth.jwt.secret is required", exception.getMessage());
    }

    @Test
    @DisplayName("발급한 액세스 토큰이 유효하면 사용자 ID를 반환한다")
    void returnsUserIdForValidAccessToken() {
        String token = jwtTokenProvider.issue(USER_ID, TokenType.ACCESS).token();

        assertEquals(USER_ID, jwtTokenProvider.validateToken(token));
    }

    @Test
    @DisplayName("JWT 형식이 아닌 토큰을 거절한다")
    void rejectsMalformedToken() {
        assertThrows(BadCredentialsException.class, () -> jwtTokenProvider.validateToken("not-a-jwt"));
    }

    @Test
    @DisplayName("다른 키로 서명한 토큰을 거절한다")
    void rejectsInvalidSignature() throws JOSEException {
        String token = sign(accessClaims().build(), OTHER_SECRET, JWSAlgorithm.HS256);

        assertThrows(BadCredentialsException.class, () -> jwtTokenProvider.validateToken(token));
    }

    @Test
    @DisplayName("서명이 유효해도 HS256이 아닌 알고리즘은 거절한다")
    void rejectsUnsupportedAlgorithm() throws JOSEException {
        String token = sign(accessClaims().build(), SECRET, JWSAlgorithm.HS512);

        assertThrows(BadCredentialsException.class, () -> jwtTokenProvider.validateToken(token));
    }

    @Test
    @DisplayName("만료된 액세스 토큰을 거절한다")
    void rejectsExpiredToken() throws JOSEException {
        JWTClaimsSet claims = accessClaims()
                .expirationTime(Date.from(Instant.now().minusSeconds(60)))
                .build();
        String token = sign(claims);

        assertThrows(BadCredentialsException.class, () -> jwtTokenProvider.validateToken(token));
    }

    @Test
    @DisplayName("리프레시 토큰은 요청 인증에 사용할 수 없다")
    void rejectsRefreshToken() {
        String token = jwtTokenProvider.issue(USER_ID, TokenType.REFRESH).token();

        assertThrows(BadCredentialsException.class, () -> jwtTokenProvider.validateToken(token));
    }

    private static JWTClaimsSet.Builder accessClaims() {
        return new JWTClaimsSet.Builder()
                .subject(USER_ID.toString())
                .expirationTime(Date.from(Instant.now().plusSeconds(3600)))
                .claim("token_use", TokenType.ACCESS.claimValue());
    }

    private static String sign(JWTClaimsSet claims) throws JOSEException {
        return sign(claims, SECRET, JWSAlgorithm.HS256);
    }

    private static String sign(JWTClaimsSet claims, byte[] secret, JWSAlgorithm algorithm) throws JOSEException {
        SignedJWT token = new SignedJWT(new JWSHeader(algorithm), claims);
        token.sign(new MACSigner(secret));
        return token.serialize();
    }
}
