package io.github.niceleeman.scalelab.board.post.api.dto;

import java.time.OffsetDateTime;

public record PostCreateResponse(
        Long postId,
        OffsetDateTime createdAt
) {
}