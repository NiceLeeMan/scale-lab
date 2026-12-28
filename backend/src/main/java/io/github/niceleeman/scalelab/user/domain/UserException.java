package io.github.niceleeman.scalelab.user.domain;

import io.github.niceleeman.scalelab.global.exception.BusinessException;

public class UserException extends BusinessException {

    public UserException(UserErrorCode errorCode) {
        super(errorCode);
    }
}
