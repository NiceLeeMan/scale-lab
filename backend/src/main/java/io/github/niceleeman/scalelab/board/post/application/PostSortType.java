package io.github.niceleeman.scalelab.board.post.application;

import org.springframework.data.domain.Sort;

public enum PostSortType {

    LATEST("createdAt", "postId"),
    LIKES("likeCount", "createdAt", "postId"),
    VIEWS("viewCount", "createdAt", "postId");

    private final Sort sort;

    PostSortType(String... properties) {
        this.sort = Sort.by(Sort.Direction.DESC, properties);
    }

    public Sort getSort() {
        return sort;
    }
}
