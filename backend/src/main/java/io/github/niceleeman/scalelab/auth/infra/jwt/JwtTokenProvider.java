package io.github.niceleeman.scalelab.auth.infra.jwt;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import io.github.niceleeman.scalelab.auth.domain.TokenType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Component;

import java.text.ParseException;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;

@Component
public class JwtTokenProvider {

    private static final JWSHeader HEADER = new JWSHeader.Builder(JWSAlgorithm.HS256)
            .type(JOSEObjectType.JWT)
            .build();

    private final MACSigner signer;
    private final MACVerifier verifier;

    public JwtTokenProvider(@Value("${auth.jwt.secret}") String base64Secret) throws JOSEException {
        if (base64Secret == null || base64Secret.isBlank()) {
            throw new IllegalStateException("auth.jwt.secret is required");
        }
        byte[] secret = Base64.getDecoder().decode(base64Secret);

        // 발급과 검증에 동일한 비밀 키를 사용한다.
        this.signer = new MACSigner(secret);
        this.verifier = new MACVerifier(secret);
    }

    // 유효한 액세스 토큰을 검증하고 인증에 사용할 사용자 ID를 반환한다.
    public Long validateToken(String token) {

        try {
            SignedJWT jwt = SignedJWT.parse(token);

            // 토큰이 지정한 알고리즘을 그대로 신뢰하지 않고 HS256만 허용한다.
            if (!JWSAlgorithm.HS256.equals(jwt.getHeader().getAlgorithm())) {
                throw new BadCredentialsException("허용되지 않은 토큰 서명 알고리즘입니다.");
            }

            if (!jwt.verify(verifier)) {
                throw new BadCredentialsException("토큰 서명이 유효하지 않습니다.");
            }

            // 서명 검증이 끝난 뒤 클레임을 확인한다.
            JWTClaimsSet claims = jwt.getJWTClaimsSet();
            Date now = new Date();
            Date expiration = claims.getExpirationTime();
            if (expiration == null || !expiration.after(now)) {
                throw new BadCredentialsException("토큰 만료 시각이 없거나 이미 만료되었습니다.");
            }

            if (!TokenType.ACCESS.claimValue().equals(claims.getClaim("token_use"))) {
                throw new BadCredentialsException("액세스 토큰이 아닙니다.");
            }

            return Long.valueOf(claims.getSubject());
        } catch (ParseException | JOSEException | NumberFormatException exception) {
            throw new BadCredentialsException("유효하지 않은 액세스 토큰입니다.", exception);
        }
    }


    /**
     * 사용자 ID와 토큰 종류로 JWT를 발급하고, 토큰 문자열과 만료 시각을 함께 반환한다.
     * 반환한 만료 시각은 리프레시 토큰을 DB에 저장할 때 사용한다.
     */
    public IssuedToken issue(Long userId, TokenType tokenType) {
        Instant expiresAt = Instant.now().plus(tokenType.lifetime());
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject(userId.toString())
                .expirationTime(Date.from(expiresAt))
                .claim("token_use", tokenType.claimValue())
                .build();
        SignedJWT token = new SignedJWT(HEADER, claims);

        try {
            token.sign(signer);
            return new IssuedToken(token.serialize(), expiresAt);
        } catch (JOSEException exception) {
            // 서명 처리 실패 시 원인을 보존해 서버 오류로 전달
            throw new IllegalStateException("Could not sign login token", exception);
        }
    }
}
