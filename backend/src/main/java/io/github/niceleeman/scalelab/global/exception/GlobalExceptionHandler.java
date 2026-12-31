package io.github.niceleeman.scalelab.global.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.transaction.TransactionException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiErrorResponse> handleBusinessException(BusinessException exception) {
        ErrorCode errorCode = exception.getErrorCode();
        ApiErrorResponse response = new ApiErrorResponse(errorCode.code(), errorCode.defaultMessage());
        return ResponseEntity.status(errorCode.status()).body(response);
    }

    @ExceptionHandler({
            MethodArgumentTypeMismatchException.class,
            MethodArgumentNotValidException.class,
            HttpMessageNotReadableException.class,
            HandlerMethodValidationException.class,
            InvalidInputException.class
    })
    public ResponseEntity<ApiErrorResponse> handleInvalidInput(Exception exception) {
        if (exception instanceof HandlerMethodValidationException validation && validation.isForReturnValue()) {
            throw validation;
        }

        return ResponseEntity.badRequest()
                .body(new ApiErrorResponse("INVALID_INPUT", "요청 인자가 올바르지 않습니다."));
    }

    @ExceptionHandler({DataAccessException.class, TransactionException.class})
    public ResponseEntity<ApiErrorResponse> handleInternalServerError(Exception exception) {
        log.error("DB 변경을 확정하지 못했습니다.", exception);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ApiErrorResponse("INTERNAL_SERVER_ERROR", "서버 처리 중 오류가 발생했습니다."));
    }

    // 인증 이후 회원 조회에 실패한 경우에도 기존 401 응답 계약을 유지한다.
    @ExceptionHandler(RequestAuthenticationException.class)
    public ResponseEntity<ApiErrorResponse> handleAuthenticationException(RequestAuthenticationException exception) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .header(HttpHeaders.WWW_AUTHENTICATE, exception.getChallenge())
                .body(new ApiErrorResponse(exception.getCode(), exception.getMessage()));
    }
}
