package io.github.niceleeman.scalelab.board.post.infra.persist.projection;

import java.time.OffsetDateTime;

public record PostListProjection(
        Long postId,
        String title,
        String nickname,
        OffsetDateTime createdAt,
        long viewCount,
        long likeCount,
        long commentCount
) {
}
