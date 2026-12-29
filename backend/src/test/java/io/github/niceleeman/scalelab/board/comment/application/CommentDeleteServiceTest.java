package io.github.niceleeman.scalelab.board.comment.application;

import io.github.niceleeman.scalelab.board.comment.api.dto.CommentDeleteResponse;
import io.github.niceleeman.scalelab.board.comment.domain.CommentErrorCode;
import io.github.niceleeman.scalelab.board.comment.domain.CommentException;
import io.github.niceleeman.scalelab.board.comment.infra.persist.entity.Comment;
import io.github.niceleeman.scalelab.board.comment.infra.persist.repository.CommentRepository;
import io.github.niceleeman.scalelab.board.post.infra.persist.repository.PostContentRepository;
import io.github.niceleeman.scalelab.user.infra.persist.entity.User;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class CommentDeleteServiceTest {

    private static final Long POST_ID = 42L;
    private static final Long COMMENT_ID = 101L;
    private static final Long REQUESTER_ID = 7L;

    private CommentRepository commentRepository;
    private CommentContentService commentContentService;

    @BeforeEach
    void setUp() {
        commentRepository = mock(CommentRepository.class);
        commentContentService = new CommentContentService(
                commentRepository, mock(PostContentRepository.class), mock(Validator.class)
        );
    }

    @Test
    @DisplayName("작성자가 자신의 댓글을 삭제하면 댓글을 삭제하고 게시글 ID와 댓글 ID를 반환한다")
    void deletesCommentWhenRequesterIsAuthor() {
        // given — 해당 게시글의 댓글이 존재하고 요청자가 댓글 작성자인 상황을 준비한다.
        User author = mock(User.class);
        given(author.getUserId()).willReturn(REQUESTER_ID);
        Comment comment = mock(Comment.class);
        given(comment.getAuthor()).willReturn(author);
        given(commentRepository.findByCommentIdAndPost_PostId(COMMENT_ID, POST_ID))
                .willReturn(Optional.of(comment));

        // when — 작성자가 자신의 댓글 삭제를 요청한다.
        CommentDeleteResponse response = commentContentService.deleteComment(POST_ID, COMMENT_ID, REQUESTER_ID);

        // then — 조회한 댓글을 삭제하고 두 ID를 문자열로 반환한다.
        verify(commentRepository).delete(comment);
        assertEquals(new CommentDeleteResponse("42", "101"), response);
    }

    @Test
    @DisplayName("다른 회원의 댓글을 삭제하려 하면 권한 오류를 반환하고 댓글을 삭제하지 않는다")
    void rejectsDeletionWhenRequesterIsNotAuthor() {
        // given — 해당 게시글의 댓글은 존재하지만 댓글 작성자가 요청자와 다른 상황을 준비한다.
        User author = mock(User.class);
        given(author.getUserId()).willReturn(8L);
        Comment comment = mock(Comment.class);
        given(comment.getAuthor()).willReturn(author);
        given(commentRepository.findByCommentIdAndPost_PostId(COMMENT_ID, POST_ID))
                .willReturn(Optional.of(comment));

        // when — 요청자가 다른 회원의 댓글 삭제를 요청한다.
        CommentException exception = assertThrows(CommentException.class,
                () -> commentContentService.deleteComment(POST_ID, COMMENT_ID, REQUESTER_ID));

        // then — COMMENT_ACCESS_DENIED로 거절하고 댓글 삭제를 호출하지 않는다.
        assertEquals(CommentErrorCode.COMMENT_ACCESS_DENIED, exception.getErrorCode());
        verify(commentRepository, never()).delete(any(Comment.class));
    }

}
