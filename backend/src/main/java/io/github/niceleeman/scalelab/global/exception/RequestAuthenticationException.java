package io.github.niceleeman.scalelab.global.exception;

/**
 * JWT 인증 모듈을 붙이기 전까지 게시글 삭제에서 Principal이 없는 요청에
 * 401 AUTH_REQUIRED와 WWW-Authenticate: Bearer를 반환하기 위한 임시 예외다.
 * JWT 인증 계층이 컨트롤러 진입 전에 이 응답을 처리하면 이 클래스와
 * 삭제 컨트롤러의 null 검사, GlobalExceptionHandler의 전용 핸들러를 함께 제거한다.
 */
public final class RequestAuthenticationException extends RuntimeException {

    private final String code;
    private final String challenge;

    private RequestAuthenticationException(String code, String message, String challenge) {
        super(message);
        this.code = code;
        this.challenge = challenge;
    }

    public static RequestAuthenticationException required() {
        return new RequestAuthenticationException("AUTH_REQUIRED", "로그인이 필요합니다.", "Bearer");
    }

    public String getCode() {
        return code;
    }

    public String getChallenge() {
        return challenge;
    }
}
