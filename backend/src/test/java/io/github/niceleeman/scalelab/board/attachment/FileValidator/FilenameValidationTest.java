package io.github.niceleeman.scalelab.board.attachment.FileValidator;

import io.github.niceleeman.scalelab.board.attachment.api.dto.UploadPrepareRequest;
import io.github.niceleeman.scalelab.board.attachment.application.validator.FileMetaDataValidator;
import io.github.niceleeman.scalelab.board.attachment.domain.AttachmentErrorCode;
import io.github.niceleeman.scalelab.board.attachment.domain.AttachmentException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import java.util.List;


import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class FilenameValidationTest {

    private final FileMetaDataValidator validator =
            new FileMetaDataValidator();

    @ParameterizedTest
    @MethodSource("invalidFilenames")
    @DisplayName("잘못된 파일명은 거부한다")
    public void rejectsInvalidFilename(
            String filename,
            AttachmentErrorCode expectedCode
    ) {
        // given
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

        assertEquals(expectedCode, exception.getErrorCode());
    }

    static List<Arguments> invalidFilenames() {
        return List.of(
                Arguments.of(
                        " ",
                        AttachmentErrorCode.INVALID_FILENAME
                ),
                Arguments.of(
                        "a".repeat(252) + ".png",
                        AttachmentErrorCode.INVALID_FILENAME
                ),
                Arguments.of(
                        "폴더/사진.png",
                        AttachmentErrorCode.INVALID_FILENAME
                ),
                Arguments.of(
                        "사진\n.png",
                        AttachmentErrorCode.INVALID_FILENAME
                )
        );
    }
}
