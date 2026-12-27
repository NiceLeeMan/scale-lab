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
import jakarta.transaction.Transactional;
import jakarta.validation.Validator;
import org.springframework.stereotype.Service;

@Service
public class CommentContentService {

    private final CommentRepository commentRepository;
    private final PostContentRepository postContentRepository;
    private final Validator validator;

    public CommentContentService(
            CommentRepository commentRepository,
            PostContentRepository postContentRepository,
            Validator validator
    ) {
        this.commentRepository = commentRepository;
        this.postContentRepository = postContentRepository;
        this.validator = validator;
    }

    @Transactional
    public CommentCreateResponse createComment(Long postId, User author, CommentCreateRequest request) {

        if (postId == null || postId <= 0 || request == null || !validator.validate(request).isEmpty()) {
            throw new InvalidInputException();
        }

        Post post = postContentRepository.findById(postId)
                .orElseThrow(() -> new PostException(PostErrorCode.POST_NOT_FOUND));

        Comment comment = commentRepository.save(new Comment(post, author, request.content()));
        return new CommentCreateResponse(
                comment.getCommentId().toString(),
                post.getPostId().toString(),
                author.getUserId().toString(),
                comment.getContent(),
                comment.getNickname(),
                comment.getCreatedAt()
        );
    }
}
