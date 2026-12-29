package io.github.niceleeman.scalelab.board.comment.application;

import io.github.niceleeman.scalelab.board.comment.api.dto.CommentListResponse;
import io.github.niceleeman.scalelab.board.comment.infra.persist.entity.Comment;
import io.github.niceleeman.scalelab.board.comment.infra.persist.repository.CommentRepository;
import io.github.niceleeman.scalelab.board.post.domain.PostErrorCode;
import io.github.niceleeman.scalelab.board.post.domain.PostException;
import io.github.niceleeman.scalelab.board.post.infra.persist.repository.PostReadRepository;
import io.github.niceleeman.scalelab.global.exception.InvalidInputException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.IntStream;

@Service
public class CommentReadService {

    private static final int PAGE_SIZE = 20;
    private static final int MAX_PAGE_NUMBERS = 5;
    private static final int FETCH_SIZE = (MAX_PAGE_NUMBERS - 1) * PAGE_SIZE + 1;

    private final CommentRepository commentRepository;
    private final PostReadRepository postReadRepository;

    public CommentReadService(CommentRepository commentRepository, PostReadRepository postReadRepository) {
        this.commentRepository = commentRepository;
        this.postReadRepository = postReadRepository;
    }

    @Transactional(readOnly = true)
    public CommentListResponse getCommentList(Long postId, String requestedPage) {
        int page = parsePage(requestedPage);

        // 게시글 확인
        if (!postReadRepository.existsById(postId)) {
            throw new PostException(PostErrorCode.POST_NOT_FOUND);
        }

        // 댓글 조회
        long offset = (page - 1L) * PAGE_SIZE;
        List<Comment> comments = commentRepository.findCommentsByPostId(postId, offset, FETCH_SIZE);

        // 응답 조립
        List<CommentListResponse.Item> items = comments.stream()
                .limit(PAGE_SIZE)
                .map(comment -> new CommentListResponse.Item(
                        comment.getCommentId().toString(),
                        comment.getAuthor() == null ? null : comment.getAuthor().getUserId().toString(),
                        comment.getContent(),
                        comment.getNickname(),
                        comment.getCreatedAt()
                ))
                .toList();

        return new CommentListResponse(items, page, buildPageNumbers(page, comments.size()));
    }

    private int parsePage(String requestedPage) {
        if (requestedPage == null) {
            return 1;
        }

        int page;
        try {
            page = Integer.parseInt(requestedPage);
        } catch (NumberFormatException exception) {
            throw new InvalidInputException();
        }

        if (page < 1) {
            throw new InvalidInputException();
        }
        return page;
    }

    private List<Integer> buildPageNumbers(int page, int fetchedCommentCount) {
        int pageCount = (fetchedCommentCount + PAGE_SIZE - 1) / PAGE_SIZE;
        int supportedPageCount = Math.min(pageCount, Integer.MAX_VALUE - page + 1);
        return IntStream.range(0, supportedPageCount)
                .map(index -> page + index)
                .boxed()
                .toList();
    }

}
