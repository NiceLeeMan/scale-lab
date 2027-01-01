package io.github.niceleeman.scalelab.board.attachment.domain;

import io.github.niceleeman.scalelab.global.exception.ErrorCode;
import org.springframework.http.HttpStatus;

public enum AttachmentErrorCode implements ErrorCode {
    DUPLICATE_FILE_ID(HttpStatus.BAD_REQUEST, "첨부파일 ID는 중복될 수 없습니다."),
    ATTACHMENT_LIMIT_EXCEEDED(HttpStatus.BAD_REQUEST, "첨부 이미지의 개수 또는 크기 제한을 초과했습니다."),
    FILE_ACCESS_DENIED(HttpStatus.FORBIDDEN, "본인이 업로드한 첨부파일만 연결할 수 있습니다."),
    FILE_NOT_FOUND(HttpStatus.NOT_FOUND, "존재하지 않는 첨부파일이 포함되어 있습니다."),
    FILE_NOT_ATTACHABLE(HttpStatus.CONFLICT, "연결할 수 없는 첨부파일이 포함되어 있습니다."),
    INVALID_FILENAME(HttpStatus.BAD_REQUEST, "파일명이 올바르지 않습니다."),
    UNSUPPORTED_FILE_EXTENSION(HttpStatus.BAD_REQUEST, "지원하지 않는 파일 확장자입니다."),
    INVALID_CONTENT_TYPE(HttpStatus.BAD_REQUEST, "파일의 MIME 타입이 올바르지 않습니다."),
    FILE_SIZE_LIMIT_EXCEEDED(HttpStatus.BAD_REQUEST, "파일 크기가 허용 범위를 벗어났습니다."),
    FILE_SIZE_MISMATCH(HttpStatus.BAD_REQUEST, "신고한 파일 크기와 실제 크기가 다릅니다."),
    INVALID_FILE_CONTENT(HttpStatus.BAD_REQUEST, "파일 내용 또는 이미지 크기가 올바르지 않습니다."),
    UPLOAD_REQUEST_NOT_FOUND(HttpStatus.NOT_FOUND, "업로드 요청이 존재하지 않습니다."),
    UPLOAD_REQUEST_NOT_COMPLETABLE(HttpStatus.CONFLICT, "사용 불가 상태이거나 완료 기한이 지난 업로드 요청입니다."),
    UPLOADED_FILE_NOT_FOUND(HttpStatus.NOT_FOUND, "업로드된 원본이 존재하지 않습니다.");

    private final HttpStatus status;
    private final String defaultMessage;

    AttachmentErrorCode(HttpStatus status, String defaultMessage) {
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
