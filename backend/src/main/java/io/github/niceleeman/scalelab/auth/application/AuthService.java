package io.github.niceleeman.scalelab.auth.application;

import io.github.niceleeman.scalelab.auth.api.dto.LoginRequest;
import io.github.niceleeman.scalelab.auth.api.dto.LoginResponse;
import io.github.niceleeman.scalelab.auth.api.dto.LogoutRequest;
import io.github.niceleeman.scalelab.auth.domain.TokenType;
import io.github.niceleeman.scalelab.auth.infra.jwt.IssuedToken;
import io.github.niceleeman.scalelab.auth.infra.jwt.JwtTokenProvider;
import io.github.niceleeman.scalelab.auth.infra.persist.entity.RefreshToken;
import io.github.niceleeman.scalelab.auth.infra.persist.repository.RefreshTokenRepository;
import io.github.niceleeman.scalelab.user.domain.UserErrorCode;
import io.github.niceleeman.scalelab.user.domain.UserException;
import io.github.niceleeman.scalelab.user.domain.UserStatus;
import io.github.niceleeman.scalelab.user.infra.persist.entity.User;
import io.github.niceleeman.scalelab.user.infra.persist.repository.UserRepository;
import jakarta.transaction.Transactional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final RefreshTokenRepository refreshTokenRepository;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenProvider jwtTokenProvider,
            RefreshTokenRepository refreshTokenRepository
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
        this.refreshTokenRepository = refreshTokenRepository;
    }

    @Transactional
    public LoginResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(request.email())
                .orElseThrow(() -> new UserException(UserErrorCode.INVALID_CREDENTIALS));

        if (user.getStatus() != UserStatus.ACTIVE ||
                !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new UserException(UserErrorCode.INVALID_CREDENTIALS);
        }

        Long userId = user.getUserId();
        IssuedToken accessToken = jwtTokenProvider.issue(userId, TokenType.ACCESS);
        IssuedToken refreshToken = jwtTokenProvider.issue(userId, TokenType.REFRESH);

        refreshTokenRepository.save(new RefreshToken(user, refreshToken.token(), refreshToken.expiresAt()));

        return new LoginResponse(accessToken.token(), refreshToken.token());
    }

    @Transactional
    public void logout(Long userId, LogoutRequest request) {
        refreshTokenRepository.revokeByTokenAndUserId(request.refreshToken(), userId);
    }
}
