package io.github.niceleeman.scalelab.board.comment.application;

import io.github.niceleeman.scalelab.board.comment.api.dto.CommentListResponse;
import io.github.niceleeman.scalelab.board.comment.infra.persist.entity.Comment;
import io.github.niceleeman.scalelab.board.comment.infra.persist.repository.CommentRepository;
import io.github.niceleeman.scalelab.board.post.domain.PostErrorCode;
import io.github.niceleeman.scalelab.board.post.domain.PostException;
import io.github.niceleeman.scalelab.board.post.infra.persist.repository.PostReadRepository;
import io.github.niceleeman.scalelab.global.exception.InvalidInputException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

class CommentReadServiceTest {

    private static final long POST_ID = 42L;

    private CommentRepository commentRepository;
    private PostReadRepository postReadRepository;
    private CommentReadService commentReadService;

    @BeforeEach
    void setUp() {
        commentRepository = mock(CommentRepository.class);
        postReadRepository = mock(PostReadRepository.class);
        commentReadService = new CommentReadService(commentRepository, postReadRepository);
    }

    @Test
    @DisplayName("페이지를 생략하면 첫 페이지의 댓글 정보를 반환한다")
    void returnsFirstPageWhenPageIsOmitted() {
        // given — 게시글이 존재하고 첫 페이지에 댓글 1개가 있다.
        OffsetDateTime createdAt = OffsetDateTime.parse("2026-12-27T10:15:30+09:00");
        Comment comment = commentWithId(101L);
        given(comment.getContent()).willReturn("댓글 내용");
        given(comment.getNickname()).willReturn("작성자");
        given(comment.getCreatedAt()).willReturn(createdAt);
        given(postReadRepository.existsById(POST_ID)).willReturn(true);
        given(commentRepository.findCommentsByPostId(POST_ID, 0L, 81)).willReturn(List.of(comment));

        // when — 페이지 번호를 생략하고 댓글을 조회한다.
        CommentListResponse response = commentReadService.getCommentList(POST_ID, null);

        // then — 1페이지가 선택되고 댓글 정보가 응답에 담긴다.
        CommentListResponse.Item item = new CommentListResponse.Item("101", null, "댓글 내용", "작성자", createdAt);
        assertEquals(new CommentListResponse(List.of(item), 1, List.of(1)), response);
    }

    @ParameterizedTest
    @MethodSource("pageNumberBoundaries")
    @DisplayName("두 번째 페이지부터 조회해 댓글은 20개까지만 담고 실제 페이지 번호를 반환한다")
    void returnsPageNumbersForFetchedComments(int fetchedCount, List<Integer> expectedPageNumbers) {
        // given — 첫 20건을 건너뛴 위치부터 댓글이 20건 또는 21건 조회된다.
        List<Comment> comments = IntStream.rangeClosed(1, fetchedCount)
                .mapToObj(CommentReadServiceTest::commentWithId)
                .toList();
        given(postReadRepository.existsById(POST_ID)).willReturn(true);
        given(commentRepository.findCommentsByPostId(POST_ID, 20L, 81)).willReturn(comments);

        // when — 댓글 목록의 2페이지를 요청한다.
        CommentListResponse response = commentReadService.getCommentList(POST_ID, "2");

        // then — 앞의 20건만 담고, 21번째 댓글이 있을 때만 3페이지 번호를 포함한다.
        List<String> expectedCommentIds = IntStream.rangeClosed(1, 20).mapToObj(String::valueOf).toList();
        assertEquals(expectedCommentIds, response.items().stream().map(CommentListResponse.Item::commentId).toList());
        assertEquals(2, response.page());
        assertEquals(expectedPageNumbers, response.pageNumbers());
    }

    private static Stream<Arguments> pageNumberBoundaries() {
        return Stream.of(
                Arguments.of(20, List.of(2)),
                Arguments.of(21, List.of(2, 3))
        );
    }

    @ParameterizedTest
    @CsvSource({"1, 0", "4, 60"})
    @DisplayName("조회 결과가 비어 있으면 요청 페이지와 빈 목록을 반환한다")
    void returnsEmptyListsWhenRequestedPageHasNoComments(int page, long offset) {
        // given — 게시글은 존재하지만 요청한 페이지에 댓글이 없다.
        given(postReadRepository.existsById(POST_ID)).willReturn(true);
        given(commentRepository.findCommentsByPostId(POST_ID, offset, 81)).willReturn(List.of());

        // when — 댓글이 없는 페이지를 요청한다.
        CommentListResponse response = commentReadService.getCommentList(POST_ID, Integer.toString(page));

        // then — 요청한 페이지 번호와 빈 댓글 목록, 빈 페이지 번호 목록을 반환한다.
        assertEquals(new CommentListResponse(List.of(), page, List.of()), response);
    }

    @Test
    @DisplayName("게시글이 없으면 POST_NOT_FOUND를 던지고 댓글을 조회하지 않는다")
    void rejectsRequestWhenPostDoesNotExist() {
        // given — 해당 ID의 게시글이 존재하지 않는다.
        given(postReadRepository.existsById(POST_ID)).willReturn(false);

        // when — 존재하지 않는 게시글의 댓글 1페이지를 요청한다.
        PostException exception = assertThrows(PostException.class,
                () -> commentReadService.getCommentList(POST_ID, "1"));

        // then — 오류 코드는 POST_NOT_FOUND이며 댓글 저장소는 호출되지 않는다.
        assertSame(PostErrorCode.POST_NOT_FOUND, exception.getErrorCode());
        verifyNoInteractions(commentRepository);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "abc", "0", "-1", "2147483648"})
    @DisplayName("유효하지 않은 페이지는 저장소를 호출하기 전에 거부한다")
    void rejectsInvalidPage(String page) {
        // given — 빈 문자열, 숫자가 아닌 값, 0 이하 또는 int 범위를 벗어난 페이지 값이다.
        Executable request = () -> commentReadService.getCommentList(POST_ID, page);

        // when — 잘못된 페이지 값으로 댓글 조회를 시도한다.
        assertThrows(InvalidInputException.class, request);

        // then — InvalidInputException으로 거부되고 어느 저장소도 호출되지 않는다.
        verifyNoInteractions(postReadRepository, commentRepository);
    }

    private static Comment commentWithId(long id) {
        Comment comment = mock(Comment.class);
        given(comment.getCommentId()).willReturn(id);
        return comment;
    }
}
