package io.github.niceleeman.scalelab.user.application;

import io.github.niceleeman.scalelab.user.api.dto.UserSignupRequest;
import io.github.niceleeman.scalelab.user.domain.UserStatus;
import io.github.niceleeman.scalelab.user.infra.persist.entity.User;
import io.github.niceleeman.scalelab.user.infra.persist.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class UserServiceTest {

    private UserRepository userRepository;
    private PasswordEncoder passwordEncoder;
    private UserService userService;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        userService = new UserService(userRepository, passwordEncoder);
    }

    @Test
    @DisplayName("사용 가능한 이메일과 닉네임으로 가입하면 활성 회원을 저장하고 회원 ID를 반환한다")
    void signsUpUserAndReturnsUserId() {
        // given — 이메일과 닉네임은 사용 가능하고, 저장에 성공하면 회원 ID가 할당된다.
        UserSignupRequest request = new UserSignupRequest("Member@example.com", "ValidPassword123", "별명");
        String passwordHash = "encoded-password";
        Long expectedUserId = 7L;
        User savedUser = mock(User.class);
        given(savedUser.getUserId()).willReturn(expectedUserId);
        given(userRepository.existsByEmail(request.email())).willReturn(false);
        given(userRepository.existsByNickname(request.nickname())).willReturn(false);
        given(passwordEncoder.encode(request.password())).willReturn(passwordHash);
        given(userRepository.save(any(User.class))).willReturn(savedUser);

        // when — 새 회원의 가입을 요청한다.
        Long userId = userService.signup(request);

        // then — 입력한 이메일과 닉네임, 인코더가 반환한 해시, 활성 상태로 저장한다.
        verify(userRepository).existsByEmail(request.email());
        verify(userRepository).existsByNickname(request.nickname());
        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        User user = userCaptor.getValue();
        assertEquals(request.email(), user.getEmail());
        assertEquals(request.nickname(), user.getNickname());
        assertEquals(passwordHash, user.getPasswordHash());
        assertEquals(UserStatus.ACTIVE, user.getStatus());
        assertEquals(expectedUserId, userId);
    }
}
