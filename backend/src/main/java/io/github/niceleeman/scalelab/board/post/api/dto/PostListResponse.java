package io.github.niceleeman.scalelab.board.post.api.dto;

import java.time.OffsetDateTime;
import java.util.List;

public record PostListResponse(
        List<Item> items,
        int page,
        String sort,
        List<Integer> pageNumbers
) {
    public record Item(
            String postId,
            String title,
            String authorNickname,
            OffsetDateTime createdAt,
            long viewCount,
            long likeCount,
            long commentCount
    ) {
    }
}
