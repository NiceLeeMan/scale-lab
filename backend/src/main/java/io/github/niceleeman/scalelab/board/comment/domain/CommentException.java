package io.github.niceleeman.scalelab.board.comment.domain;

import io.github.niceleeman.scalelab.global.exception.BusinessException;

public class CommentException extends BusinessException {

    public CommentException(CommentErrorCode errorCode) {
        super(errorCode);
    }
}
