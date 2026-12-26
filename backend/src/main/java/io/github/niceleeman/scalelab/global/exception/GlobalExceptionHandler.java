package io.github.niceleeman.scalelab.global.exception;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiErrorResponse> handleBusinessException(BusinessException exception) {
        ErrorCode errorCode = exception.getErrorCode();
        ApiErrorResponse response = new ApiErrorResponse(errorCode.code(), errorCode.defaultMessage());
        return ResponseEntity.status(errorCode.status()).body(response);
    }
}
