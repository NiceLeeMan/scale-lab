package io.github.niceleeman.scalelab.global.exception;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiErrorResponse> handleBusinessException(BusinessException exception) {
        ErrorCode errorCode = exception.getErrorCode();
        ApiErrorResponse response = new ApiErrorResponse(errorCode.code(), errorCode.defaultMessage());
        return ResponseEntity.status(errorCode.status()).body(response);
    }

    @ExceptionHandler({MethodArgumentTypeMismatchException.class, HandlerMethodValidationException.class})
    public ResponseEntity<ApiErrorResponse> handleInvalidInput(Exception exception) {
        if (exception instanceof HandlerMethodValidationException validation && validation.isForReturnValue()) {
            throw validation;
        }

        return ResponseEntity.badRequest()
                .body(new ApiErrorResponse("INVALID_INPUT", "요청 인자가 올바르지 않습니다."));
    }
}
