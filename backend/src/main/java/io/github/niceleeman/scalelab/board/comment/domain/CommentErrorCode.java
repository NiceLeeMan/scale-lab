package io.github.niceleeman.scalelab.board.comment.domain;

import io.github.niceleeman.scalelab.global.exception.ErrorCode;
import org.springframework.http.HttpStatus;

public enum CommentErrorCode implements ErrorCode {
    COMMENT_ACCESS_DENIED(HttpStatus.FORBIDDEN, "댓글을 삭제할 권한이 없습니다.");

    private final HttpStatus status;
    private final String defaultMessage;

    CommentErrorCode(HttpStatus status, String defaultMessage) {
        this.status = status;
        this.defaultMessage = defaultMessage;
    }

    @Override
    public String code() {
        return name();
    }

    @Override
    public HttpStatus status() {
        return status;
    }

    @Override
    public String defaultMessage() {
        return defaultMessage;
    }
}
