package io.github.niceleeman.scalelab.board.post.api.dto;

import io.github.niceleeman.scalelab.board.attachment.domain.FileType;
import io.github.niceleeman.scalelab.board.post.infra.persist.entity.Post;

import java.time.OffsetDateTime;
import java.util.List;

public record PostDetailResponse(
        String postId,
        Long authorId,
        String title,
        String content,
        String authorNickname,
        OffsetDateTime createdAt,
        long viewCount,
        long likeCount,
        long commentCount,
        boolean likedByMe,
        List<AttachmentItem> attachments
) {
    public static PostDetailResponse from(Post post, boolean likedByMe, List<AttachmentItem> attachments) {
        return new PostDetailResponse(
                post.getPostId().toString(),
                post.getUserId(),
                post.getTitle(),
                post.getContent(),
                post.getNickname(),
                post.getCreatedAt(),
                post.getViewCount(),
                post.getLikeCount(),
                post.getCommentCount(),
                likedByMe,
                attachments
        );
    }

    public record AttachmentItem(
            Long fileId,
            FileType fileType,
            String originalFilename,
            long sizeBytes,
            String accessUrl
    ) {
    }
}
