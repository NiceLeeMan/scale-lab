package io.github.niceleeman.scalelab.global.exception;

public abstract class BusinessException extends RuntimeException {

    private final ErrorCode errorCode;

    protected BusinessException(ErrorCode errorCode) {
        super(errorCode.defaultMessage());
        this.errorCode = errorCode;
    }

    public final ErrorCode getErrorCode() {
        return errorCode;
    }
}
