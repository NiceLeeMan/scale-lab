package io.github.niceleeman.scalelab.board.post.domain;

import io.github.niceleeman.scalelab.global.exception.ErrorCode;
import org.springframework.http.HttpStatus;

public enum PostErrorCode implements ErrorCode {
    POST_ACCESS_DENIED(HttpStatus.FORBIDDEN, "게시글을 삭제할 권한이 없습니다."),
    POST_UPDATE_ACCESS_DENIED(HttpStatus.FORBIDDEN, "게시글을 수정할 권한이 없습니다."),
    POST_NOT_FOUND(HttpStatus.NOT_FOUND, "게시글이 존재하지 않습니다.");

    private final HttpStatus status;
    private final String defaultMessage;

    PostErrorCode(HttpStatus status, String defaultMessage) {
        this.status = status;
        this.defaultMessage = defaultMessage;
    }

    @Override
    public HttpStatus status() {
        return status;
    }

    @Override
    public String code() {
        return name();
    }

    @Override
    public String defaultMessage() {
        return defaultMessage;
    }
}
