package io.github.niceleeman.scalelab.board.comment.application;

import io.github.niceleeman.scalelab.board.comment.api.dto.CommentCreateRequest;
import io.github.niceleeman.scalelab.board.comment.api.dto.CommentCreateResponse;
import io.github.niceleeman.scalelab.board.comment.infra.persist.entity.Comment;
import io.github.niceleeman.scalelab.board.comment.infra.persist.repository.CommentRepository;
import io.github.niceleeman.scalelab.board.post.domain.PostErrorCode;
import io.github.niceleeman.scalelab.board.post.domain.PostException;
import io.github.niceleeman.scalelab.board.post.infra.persist.entity.Post;
import io.github.niceleeman.scalelab.board.post.infra.persist.repository.PostContentRepository;
import io.github.niceleeman.scalelab.global.exception.InvalidInputException;
import io.github.niceleeman.scalelab.user.infra.persist.entity.User;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class CommentContentServiceTest {

    private static ValidatorFactory validatorFactory;

    private CommentRepository commentRepository;
    private PostContentRepository postContentRepository;
    private CommentContentService commentContentService;

    @BeforeAll
    static void setUpValidatorFactory() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
    }

    @AfterAll
    static void closeValidatorFactory() {
        validatorFactory.close();
    }

    @BeforeEach
    void setUp() {
        commentRepository = mock(CommentRepository.class);
        postContentRepository = mock(PostContentRepository.class);
        commentContentService = new CommentContentService(
                commentRepository,
                postContentRepository,
                validatorFactory.getValidator()
        );
    }

    @Test
    @DisplayName("정리한 본문이 500 코드 포인트면 댓글을 저장하고 생성 정보를 반환한다")
    void createsCommentAndReturnsSavedComment() {
        Post post = mock(Post.class);
        given(post.getPostId()).willReturn(42L);
        given(postContentRepository.findById(42L)).willReturn(Optional.of(post));

        User author = mock(User.class);
        given(author.getUserId()).willReturn(7L);
        given(author.getNickname()).willReturn("작성자");

        String content = "🙂".repeat(498) + "\n끝";
        CommentCreateRequest request = new CommentCreateRequest(" \t" + content + "\r\n");
        OffsetDateTime createdAt = OffsetDateTime.parse("2026-11-27T11:00:00Z");
        Comment savedComment = mock(Comment.class);
        given(savedComment.getCommentId()).willReturn(101L);
        given(savedComment.getContent()).willReturn(content);
        given(savedComment.getNickname()).willReturn("작성자");
        given(savedComment.getCreatedAt()).willReturn(createdAt);
        given(commentRepository.save(any(Comment.class))).willReturn(savedComment);

        CommentCreateResponse response = commentContentService.createComment(42L, author, request);

        ArgumentCaptor<Comment> commentCaptor = ArgumentCaptor.forClass(Comment.class);
        verify(commentRepository).save(commentCaptor.capture());
        Comment comment = commentCaptor.getValue();

        assertSame(post, comment.getPost());
        assertSame(author, comment.getAuthor());
        assertEquals("작성자", comment.getNickname());
        assertEquals(content, comment.getContent());
        assertEquals(new CommentCreateResponse("101", "42", "7", content, "작성자", createdAt), response);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidRequests")
    @DisplayName("잘못된 입력은 게시글 조회 전에 거부한다")
    void rejectsInvalidInput(String scenario, Long postId, CommentCreateRequest request) {
        User author = new User("작성자");

        assertThrows(InvalidInputException.class,
                () -> commentContentService.createComment(postId, author, request));

        verifyNoInteractions(postContentRepository, commentRepository);
    }

    private static Stream<Arguments> invalidRequests() {
        CommentCreateRequest validRequest = new CommentCreateRequest("댓글");
        return Stream.of(
                Arguments.of("게시글 ID 누락", null, validRequest),
                Arguments.of("게시글 ID가 0", 0L, validRequest),
                Arguments.of("게시글 ID가 음수", -1L, validRequest),
                Arguments.of("요청 본문 누락", 42L, null),
                Arguments.of("댓글 내용이 null", 42L, new CommentCreateRequest(null)),
                Arguments.of("댓글 내용이 공백뿐임", 42L, new CommentCreateRequest(" \t\n ")),
                Arguments.of("댓글 내용이 501 코드 포인트", 42L, new CommentCreateRequest("🙂".repeat(501)))
        );
    }

    @Test
    @DisplayName("게시글이 없으면 POST_NOT_FOUND를 던지고 댓글을 저장하지 않는다")
    void rejectsCommentWhenPostDoesNotExist() {
        given(postContentRepository.findById(42L)).willReturn(Optional.empty());

        PostException exception = assertThrows(PostException.class,
                () -> commentContentService.createComment(42L, new User("작성자"), new CommentCreateRequest("댓글")));

        assertSame(PostErrorCode.POST_NOT_FOUND, exception.getErrorCode());
        verifyNoInteractions(commentRepository);
    }
}
