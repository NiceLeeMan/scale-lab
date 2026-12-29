package io.github.niceleeman.scalelab.user.application;

import io.github.niceleeman.scalelab.board.attachment.infra.persist.repository.AttachmentRepository;
import io.github.niceleeman.scalelab.board.attachment.infra.persist.repository.UploadRequestRepository;
import io.github.niceleeman.scalelab.board.comment.infra.persist.repository.CommentRepository;
import io.github.niceleeman.scalelab.board.post.infra.persist.repository.PostContentRepository;
import io.github.niceleeman.scalelab.board.post.infra.persist.repository.PostLikeRepository;
import io.github.niceleeman.scalelab.global.exception.RequestAuthenticationException;
import io.github.niceleeman.scalelab.user.api.dto.UserSignupRequest;
import io.github.niceleeman.scalelab.user.domain.UserStatus;
import io.github.niceleeman.scalelab.user.infra.persist.entity.User;
import io.github.niceleeman.scalelab.user.infra.persist.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class UserServiceTest {

    private UserRepository userRepository;
    private PasswordEncoder passwordEncoder;
    private PostContentRepository postContentRepository;
    private CommentRepository commentRepository;
    private PostLikeRepository postLikeRepository;
    private AttachmentRepository attachmentRepository;
    private UploadRequestRepository uploadRequestRepository;
    private UserService userService;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        postContentRepository = mock(PostContentRepository.class);
        commentRepository = mock(CommentRepository.class);
        postLikeRepository = mock(PostLikeRepository.class);
        attachmentRepository = mock(AttachmentRepository.class);
        uploadRequestRepository = mock(UploadRequestRepository.class);
        userService = new UserService(userRepository, passwordEncoder, postContentRepository,
                commentRepository, postLikeRepository, attachmentRepository, uploadRequestRepository);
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

    @Test
    @DisplayName("존재하지 않는 회원의 탈퇴는 인증 예외로 거절하고 데이터를 변경하지 않는다")
    void rejectsWithdrawalForMissingUser() {
        given(userRepository.findById(7L)).willReturn(Optional.empty());

        assertThrows(RequestAuthenticationException.class, () -> userService.withdraw(7L));

        verify(userRepository, never()).delete(any(User.class));
        verifyNoInteractions(postContentRepository, commentRepository, postLikeRepository,
                attachmentRepository, uploadRequestRepository);
    }

    @Test
    @DisplayName("회원 연결 해제 실패를 전파하고 회원 삭제를 진행하지 않는다")
    void propagatesDetachmentFailureWithoutDeletingUser() {
        User user = new User("별명");
        given(userRepository.findById(7L)).willReturn(Optional.of(user));
        doThrow(new DataIntegrityViolationException("연결 해제 실패"))
                .when(commentRepository).detachUser(7L);

        assertThrows(DataIntegrityViolationException.class, () -> userService.withdraw(7L));

        verify(userRepository, never()).delete(any(User.class));
        verifyNoInteractions(postLikeRepository, attachmentRepository, uploadRequestRepository);
    }
}
