package io.github.niceleeman.scalelab.auth.application;

import io.github.niceleeman.scalelab.auth.api.dto.LoginRequest;
import io.github.niceleeman.scalelab.auth.api.dto.LoginResponse;
import io.github.niceleeman.scalelab.auth.domain.TokenType;
import io.github.niceleeman.scalelab.auth.infra.jwt.JwtTokenProvider;
import io.github.niceleeman.scalelab.user.domain.UserErrorCode;
import io.github.niceleeman.scalelab.user.domain.UserException;
import io.github.niceleeman.scalelab.user.domain.UserStatus;
import io.github.niceleeman.scalelab.user.infra.persist.entity.User;
import io.github.niceleeman.scalelab.user.infra.persist.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenProvider jwtTokenProvider
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
    }

    public LoginResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(request.email())
                .orElseThrow(() -> new UserException(UserErrorCode.INVALID_CREDENTIALS));

        if (user.getStatus() != UserStatus.ACTIVE ||
                !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new UserException(UserErrorCode.INVALID_CREDENTIALS);
        }

        Long userId = user.getUserId();
        return new LoginResponse(
                jwtTokenProvider.issue(userId, TokenType.ACCESS),
                jwtTokenProvider.issue(userId, TokenType.REFRESH)
        );
    }
}
