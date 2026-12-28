package io.github.niceleeman.scalelab.auth.infra.jwt;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.KeyLengthException;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import io.github.niceleeman.scalelab.auth.domain.TokenType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Base64;
import java.util.Date;

@Component
public class JwtTokenProvider {

    private static final JWSHeader HEADER = new JWSHeader.Builder(JWSAlgorithm.HS256)
            .type(JOSEObjectType.JWT)
            .build();

    private final MACSigner signer;

    public JwtTokenProvider(@Value("${auth.jwt.secret:}") String base64Secret) throws KeyLengthException {
        // 토큰에 대해 서명을 생성하는 객체
        this.signer = base64Secret.isBlank() ? null : new MACSigner(Base64.getDecoder().decode(base64Secret));
    }

    //JWT에서 토큰을 생성하는 행위를 issue라고 함.
    public String issue(Long userId, TokenType tokenType) {
        if (signer == null) {
            // 비밀 키가 설정되지 않아 토큰을 발급할 수 없는 경우
            throw new IllegalStateException("AUTH_JWT_SECRET is required to issue login tokens");
        }

        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .subject(userId.toString())
                .expirationTime(Date.from(Instant.now().plus(tokenType.lifetime())))
                .claim("token_use", tokenType.claimValue())
                .build();
        SignedJWT token = new SignedJWT(HEADER, claims);

        try {
            token.sign(signer);
            return token.serialize();
        } catch (JOSEException exception) {
            // 서명 처리 실패 시 원인을 보존해 서버 오류로 전달
            throw new IllegalStateException("Could not sign login token", exception);
        }
    }
}
