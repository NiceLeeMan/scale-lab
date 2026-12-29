package io.github.niceleeman.scalelab.board.comment.api.dto;

import java.time.OffsetDateTime;
import java.util.List;

public record CommentListResponse(
        List<Item> items,
        int page,
        List<Integer> pageNumbers
) {
    public record Item(
            String commentId,
            String authorId,
            String content,
            String authorNickname,
            OffsetDateTime createdAt
    ) {
    }
}
