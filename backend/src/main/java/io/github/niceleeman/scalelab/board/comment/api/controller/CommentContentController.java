package io.github.niceleeman.scalelab.board.comment.api.controller;

import io.github.niceleeman.scalelab.board.comment.api.dto.CommentCreateRequest;
import io.github.niceleeman.scalelab.board.comment.api.dto.CommentCreateResponse;
import io.github.niceleeman.scalelab.board.comment.api.dto.CommentDeleteResponse;
import io.github.niceleeman.scalelab.board.comment.application.CommentContentService;
import io.github.niceleeman.scalelab.global.exception.RequestAuthenticationException;
import io.github.niceleeman.scalelab.user.infra.persist.entity.User;
import io.github.niceleeman.scalelab.user.infra.persist.repository.UserRepository;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;

@RestController
@RequestMapping("/api/posts/{postId}/comments")
public class CommentContentController {

    private final CommentContentService commentContentService;
    private final UserRepository userRepository;

    public CommentContentController(
            CommentContentService commentContentService,
            UserRepository userRepository
    ) {
        this.commentContentService = commentContentService;
        this.userRepository = userRepository;
    }

    @PostMapping
    public ResponseEntity<CommentCreateResponse> createComment(
            @PathVariable("postId") @Positive Long postId,
            @RequestBody CommentCreateRequest request,
            Principal principal
    ) {
        if (principal == null) {
            throw RequestAuthenticationException.required();
        }

        Long authorId = Long.valueOf(principal.getName());
        User author = userRepository.findById(authorId)
                .orElseThrow(RequestAuthenticationException::required);

        CommentCreateResponse response = commentContentService.createComment(postId, author, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @DeleteMapping("/{commentId}")
    public ResponseEntity<CommentDeleteResponse> deleteComment(
            @PathVariable("postId") @Positive Long postId,
            @PathVariable("commentId") @Positive Long commentId,
            Principal principal
    ) {
        if (principal == null) {
            throw RequestAuthenticationException.required();
        }

        Long requesterId = Long.valueOf(principal.getName());
        userRepository.findById(requesterId)
                .orElseThrow(RequestAuthenticationException::required);

        CommentDeleteResponse response = commentContentService.deleteComment(postId, commentId, requesterId);
        return ResponseEntity.ok(response);
    }
}
