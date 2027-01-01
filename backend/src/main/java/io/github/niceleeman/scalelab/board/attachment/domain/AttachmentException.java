package io.github.niceleeman.scalelab.board.attachment.domain;

import io.github.niceleeman.scalelab.global.exception.BusinessException;

public class AttachmentException extends BusinessException {

    public AttachmentException(AttachmentErrorCode errorCode) {
        super(errorCode);
    }

    public AttachmentException(AttachmentErrorCode errorCode, Throwable cause) {
        this(errorCode);
        initCause(cause);
    }
}
