package io.github.niceleeman.scalelab.board.attachment.FileValidator;

import io.github.niceleeman.scalelab.board.attachment.api.dto.UploadPrepareRequest;
import io.github.niceleeman.scalelab.board.attachment.application.validator.FileMetaDataValidator;
import io.github.niceleeman.scalelab.board.attachment.domain.AttachmentErrorCode;
import io.github.niceleeman.scalelab.board.attachment.domain.AttachmentException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class FileSizeValidationTest {

    private final FileMetaDataValidator validator =
            new FileMetaDataValidator();

    @Test
    @DisplayName("0바이트 이미지는 거부한다")
    public void rejectsZeroSizedImage() {
        // given
        UploadPrepareRequest request = new UploadPrepareRequest(
                "사진.png",
                0,
                "image/png"
        );

        // when & then
        AttachmentException exception = assertThrows(
                AttachmentException.class,
                () -> validator.validate(request)
        );

        assertEquals(
                AttachmentErrorCode.FILE_SIZE_LIMIT_EXCEEDED,
                exception.getErrorCode()
        );
    }

    @Test
    @DisplayName("1바이트 이미지를 허용하고 파일명의 앞뒤 공백을 제거한다")
    public void acceptsMinimumSizedImageAndStripsFilename() {
        // given
        UploadPrepareRequest request = new UploadPrepareRequest(
                " 사진.png ",
                1,
                "image/png"
        );

        // when
        String result = validator.validate(request);

        // then
        assertEquals("사진.png", result);
    }

    @Test
    @DisplayName("최대 크기인 5242880바이트 이미지는 허용한다")
    public void acceptsMaximumSizedImage() {
        // given
        UploadPrepareRequest request = new UploadPrepareRequest(
                "사진.png",
                5_242_880,
                "image/png"
        );

        // when
        String result = validator.validate(request);

        // then
        assertEquals("사진.png", result);
    }

    @Test
    @DisplayName("최대 크기를 1바이트 초과하는 이미지는 거부한다")
    public void rejectsOversizedImage() {
        // given
        UploadPrepareRequest request = new UploadPrepareRequest(
                "사진.png",
                5_242_881,
                "image/png"
        );

        // when & then
        AttachmentException exception = assertThrows(
                AttachmentException.class,
                () -> validator.validate(request)
        );

        assertEquals(
                AttachmentErrorCode.FILE_SIZE_LIMIT_EXCEEDED,
                exception.getErrorCode()
        );
    }

    @Test
    @DisplayName("0바이트 문서는 거부한다")
    public void rejectsZeroSizedDocument() {
        // given
        UploadPrepareRequest request = new UploadPrepareRequest(
                "문서.pdf",
                0,
                "application/pdf"
        );

        // when & then
        AttachmentException exception = assertThrows(
                AttachmentException.class,
                () -> validator.validate(request)
        );

        assertEquals(
                AttachmentErrorCode.FILE_SIZE_LIMIT_EXCEEDED,
                exception.getErrorCode()
        );
    }

    @Test
    @DisplayName("최소 크기인 1바이트 문서는 허용한다")
    public void acceptsMinimumSizedDocument() {
        // given
        UploadPrepareRequest request = new UploadPrepareRequest(
                "문서.pdf",
                1,
                "application/pdf"
        );

        // when
        String result = validator.validate(request);

        // then
        assertEquals("문서.pdf", result);
    }

    @Test
    @DisplayName("최대 크기인 20971520바이트 문서는 허용한다")
    public void acceptsMaximumSizedDocument() {
        // given
        UploadPrepareRequest request = new UploadPrepareRequest(
                "문서.pdf",
                20_971_520,
                "application/pdf"
        );

        // when
        String result = validator.validate(request);

        // then
        assertEquals("문서.pdf", result);
    }

    @Test
    @DisplayName("최대 크기를 1바이트 초과하는 문서는 거부한다")
    public void rejectsOversizedDocument() {
        // given
        UploadPrepareRequest request = new UploadPrepareRequest(
                "문서.pdf",
                20_971_521,
                "application/pdf"
        );

        // when & then
        AttachmentException exception = assertThrows(
                AttachmentException.class,
                () -> validator.validate(request)
        );

        assertEquals(
                AttachmentErrorCode.FILE_SIZE_LIMIT_EXCEEDED,
                exception.getErrorCode()
        );
    }
}
