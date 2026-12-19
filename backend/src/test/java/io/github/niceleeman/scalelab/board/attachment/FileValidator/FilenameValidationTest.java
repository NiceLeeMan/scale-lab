package io.github.niceleeman.scalelab.board.attachment.FileValidator;

import io.github.niceleeman.scalelab.board.attachment.api.dto.UploadPrepareRequest;
import io.github.niceleeman.scalelab.board.attachment.application.validator.FileMetaDataValidator;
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
            String expectedMessage
    ) {
        // given
        UploadPrepareRequest request = new UploadPrepareRequest(
                filename,
                1024,
                "image/png"
        );

        // when & then
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> validator.validate(request)
        );

        assertEquals(expectedMessage, exception.getMessage());
    }

    static List<Arguments> invalidFilenames() {
        return List.of(
                Arguments.of(
                        " ",
                        "파일명은 1~255자여야 합니다."
                ),
                Arguments.of(
                        "a".repeat(252) + ".png",
                        "파일명은 1~255자여야 합니다."
                ),
                Arguments.of(
                        "폴더/사진.png",
                        "파일명에 경로 구분자를 사용할 수 없습니다."
                ),
                Arguments.of(
                        "사진\n.png",
                        "파일명에 제어문자를 사용할 수 없습니다."
                )
        );
    }
}