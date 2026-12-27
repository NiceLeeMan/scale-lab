package io.github.niceleeman.scalelab.board.comment.api.dto;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.OffsetDateTime;

public record CommentCreateResponse(
        String commentId,
        String postId,
        String authorId,
        String content,
        String authorNickname,
        @JsonFormat(shape = JsonFormat.Shape.STRING)
        OffsetDateTime createdAt
) {
}
