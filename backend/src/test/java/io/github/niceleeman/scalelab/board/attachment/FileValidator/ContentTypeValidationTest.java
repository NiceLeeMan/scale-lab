package io.github.niceleeman.scalelab.board.attachment.FileValidator;

import io.github.niceleeman.scalelab.board.attachment.api.dto.UploadPrepareRequest;
import io.github.niceleeman.scalelab.board.attachment.application.validator.FileMetaDataValidator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class ContentTypeValidationTest {

    private final FileMetaDataValidator validator =
            new FileMetaDataValidator();

    @Test
    @DisplayName("형식이 올바르지 않은 MIME 타입은 거부한다")
    public void rejectsMalformedContentType() {
        // given
        UploadPrepareRequest request = new UploadPrepareRequest(
                "사진.png",
                1024,
                "image"
        );

        // when & then
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> validator.validate(request)
        );

        assertEquals(
                "유효하지 않은 MIME 타입입니다.",
                exception.getMessage()
        );
    }

    @Test
    @DisplayName("전체 와일드카드 MIME 타입은 거부한다")
    public void rejectsWildcardContentType() {
        // given
        UploadPrepareRequest request = new UploadPrepareRequest(
                "사진.png",
                1024,
                "*/*"
        );

        // when & then
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> validator.validate(request)
        );

        assertEquals(
                "구체적인 MIME 타입이 필요합니다.",
                exception.getMessage()
        );
    }

    @Test
    @DisplayName("하위 타입이 와일드카드인 MIME 타입은 거부한다")
    public void rejectsWildcardContentSubtype() {
        // given
        UploadPrepareRequest request = new UploadPrepareRequest(
                "사진.png",
                1024,
                "image/*"
        );

        // when & then
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> validator.validate(request)
        );

        assertEquals(
                "구체적인 MIME 타입이 필요합니다.",
                exception.getMessage()
        );
    }
}