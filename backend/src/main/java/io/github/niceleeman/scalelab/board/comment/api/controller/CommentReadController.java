package io.github.niceleeman.scalelab.board.comment.api.controller;

import io.github.niceleeman.scalelab.board.comment.api.dto.CommentListResponse;
import io.github.niceleeman.scalelab.board.comment.application.CommentReadService;
import jakarta.validation.constraints.Positive;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class CommentReadController {

    private final CommentReadService commentReadService;

    public CommentReadController(CommentReadService commentReadService) {
        this.commentReadService = commentReadService;
    }

    @GetMapping("/api/posts/{postId}/comments")
    public ResponseEntity<CommentListResponse> getCommentList(
            @PathVariable("postId") @Positive Long postId,
            @RequestParam(name = "page", required = false) String page
    ) {
        return ResponseEntity.ok(commentReadService.getCommentList(postId, page));
    }
}
