package io.github.niceleeman.scalelab.auth.application;

import io.github.niceleeman.scalelab.auth.api.dto.LoginRequest;
import io.github.niceleeman.scalelab.auth.api.dto.LoginResponse;
import io.github.niceleeman.scalelab.auth.domain.TokenType;
import io.github.niceleeman.scalelab.auth.infra.jwt.IssuedToken;
import io.github.niceleeman.scalelab.auth.infra.jwt.JwtTokenProvider;
import io.github.niceleeman.scalelab.auth.infra.persist.repository.RefreshTokenRepository;
import io.github.niceleeman.scalelab.user.domain.UserErrorCode;
import io.github.niceleeman.scalelab.user.domain.UserException;
import io.github.niceleeman.scalelab.user.domain.UserStatus;
import io.github.niceleeman.scalelab.user.infra.persist.entity.User;
import io.github.niceleeman.scalelab.user.infra.persist.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class AuthServiceTest {

    private UserRepository userRepository;
    private PasswordEncoder passwordEncoder;
    private JwtTokenProvider jwtTokenProvider;
    private RefreshTokenRepository refreshTokenRepository;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        jwtTokenProvider = mock(JwtTokenProvider.class);
        refreshTokenRepository = mock(RefreshTokenRepository.class);
        authService = new AuthService(userRepository, passwordEncoder, jwtTokenProvider, refreshTokenRepository);
    }

    @Test
    @DisplayName("이메일과 비밀번호가 일치하면 액세스 토큰과 리프레시 토큰을 발급한다")
    void issuesTokensWhenLoginSucceeds() {
        // given
        LoginRequest request = new LoginRequest("member@example.com", "ValidPassword123");
        User user = mock(User.class);
        given(user.getUserId()).willReturn(7L);
        given(user.getStatus()).willReturn(UserStatus.ACTIVE);
        given(user.getPasswordHash()).willReturn("encoded-password");
        given(userRepository.findByEmail(request.email())).willReturn(Optional.of(user));
        given(passwordEncoder.matches(request.password(), "encoded-password")).willReturn(true);
        given(jwtTokenProvider.issue(7L, TokenType.ACCESS))
                .willReturn(new IssuedToken("access-token", Instant.now().plus(TokenType.ACCESS.lifetime())));
        given(jwtTokenProvider.issue(7L, TokenType.REFRESH))
                .willReturn(new IssuedToken("refresh-token", Instant.now().plus(TokenType.REFRESH.lifetime())));

        // when
        LoginResponse response = authService.login(request);

        // then
        assertEquals("access-token", response.accessToken());
        assertEquals("refresh-token", response.refreshToken());
        verify(jwtTokenProvider).issue(7L, TokenType.ACCESS);
        verify(jwtTokenProvider).issue(7L, TokenType.REFRESH);
    }

    @Test
    @DisplayName("등록되지 않은 이메일이면 로그인을 거절하고 토큰을 발급하지 않는다")
    void rejectsUnregisteredEmail() {
        // given
        LoginRequest request = new LoginRequest("missing@example.com", "ValidPassword123");
        given(userRepository.findByEmail(request.email())).willReturn(Optional.empty());

        // when
        UserException exception = assertThrows(UserException.class, () -> authService.login(request));

        // then
        assertEquals(UserErrorCode.INVALID_CREDENTIALS, exception.getErrorCode());
        verifyNoInteractions(passwordEncoder, jwtTokenProvider);
    }

    @Test
    @DisplayName("비밀번호가 일치하지 않으면 로그인을 거절하고 토큰을 발급하지 않는다")
    void rejectsIncorrectPassword() {
        // given
        LoginRequest request = new LoginRequest("member@example.com", "WrongPassword123");
        User user = mock(User.class);
        given(user.getStatus()).willReturn(UserStatus.ACTIVE);
        given(user.getPasswordHash()).willReturn("encoded-password");
        given(userRepository.findByEmail(request.email())).willReturn(Optional.of(user));
        given(passwordEncoder.matches(request.password(), "encoded-password")).willReturn(false);

        // when
        UserException exception = assertThrows(UserException.class, () -> authService.login(request));

        // then
        assertEquals(UserErrorCode.INVALID_CREDENTIALS, exception.getErrorCode());
        verify(passwordEncoder).matches(request.password(), "encoded-password");
        verifyNoInteractions(jwtTokenProvider);
    }
}
