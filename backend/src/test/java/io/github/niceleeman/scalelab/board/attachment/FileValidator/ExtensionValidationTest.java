package io.github.niceleeman.scalelab.board.attachment.FileValidator;

import io.github.niceleeman.scalelab.board.attachment.api.dto.UploadPrepareRequest;
import io.github.niceleeman.scalelab.board.attachment.application.validator.FileMetaDataValidator;
import io.github.niceleeman.scalelab.board.attachment.domain.AttachmentErrorCode;
import io.github.niceleeman.scalelab.board.attachment.domain.AttachmentException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class ExtensionValidationTest {

    private final FileMetaDataValidator validator =
            new FileMetaDataValidator();

    @Test
    @DisplayName("대문자 확장자를 허용하고 파일명의 대소문자를 유지한다")
    public void acceptsUppercaseExtension() {
        // given
        String filename = "사진.PNG";

        UploadPrepareRequest request = new UploadPrepareRequest(
                filename,
                1024,
                "image/png"
        );

        // when
        String result = validator.validate(request);

        // then
        assertEquals("사진.PNG", result);
    }

    @Test
    @DisplayName("점이 여러 개인 파일명도 마지막 확장자가 허용되면 통과한다")
    public void acceptsFilenameWithMultipleDots() {
        // given
        String filename = "사진.backup.png";

        UploadPrepareRequest request = new UploadPrepareRequest(
                filename,
                1024,
                "image/png"
        );

        // when
        String result = validator.validate(request);

        // then
        assertEquals("사진.backup.png", result);
    }

    @Test
    @DisplayName("확장자 구분점이 없는 파일명은 거부한다")
    public void rejectsFilenameWithoutDot() {
        // given
        String filename = "사진";

        UploadPrepareRequest request = new UploadPrepareRequest(
                filename,
                1024,
                "image/png"
        );

        // when & then
        AttachmentException exception = assertThrows(
                AttachmentException.class,
                () -> validator.validate(request)
        );

        assertEquals(
                AttachmentErrorCode.INVALID_FILENAME,
                exception.getErrorCode()
        );
    }

    @Test
    @DisplayName("확장자 앞에 파일명이 없으면 거부한다")
    public void rejectsFilenameStartingWithOnlyDot() {
        // given
        String filename = ".png";

        UploadPrepareRequest request = new UploadPrepareRequest(
                filename,
                1024,
                "image/png"
        );

        // when & then
        AttachmentException exception = assertThrows(
                AttachmentException.class,
                () -> validator.validate(request)
        );

        assertEquals(
                AttachmentErrorCode.INVALID_FILENAME,
                exception.getErrorCode()
        );
    }

    @Test
    @DisplayName("점으로 끝나 확장자가 없는 파일명은 거부한다")
    public void rejectsFilenameEndingWithDot() {
        // given
        String filename = "사진.";

        UploadPrepareRequest request = new UploadPrepareRequest(
                filename,
                1024,
                "image/png"
        );

        // when & then
        AttachmentException exception = assertThrows(
                AttachmentException.class,
                () -> validator.validate(request)
        );

        assertEquals(
                AttachmentErrorCode.INVALID_FILENAME,
                exception.getErrorCode()
        );
    }

    @Test
    @DisplayName("허용하지 않는 확장자는 거부한다")
    public void rejectsUnsupportedExtension() {
        // given
        String filename = "파일.exe";

        UploadPrepareRequest request = new UploadPrepareRequest(
                filename,
                1024,
                "image/png"
        );

        // when & then
        AttachmentException exception = assertThrows(
                AttachmentException.class,
                () -> validator.validate(request)
        );

        assertEquals(
                AttachmentErrorCode.UNSUPPORTED_FILE_EXTENSION,
                exception.getErrorCode()
        );
    }
}
