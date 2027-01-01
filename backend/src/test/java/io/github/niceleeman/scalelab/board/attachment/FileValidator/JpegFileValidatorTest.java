package io.github.niceleeman.scalelab.board.attachment.FileValidator;

import io.github.niceleeman.scalelab.board.attachment.domain.AttachmentErrorCode;
import io.github.niceleeman.scalelab.board.attachment.domain.AttachmentException;

import io.github.niceleeman.scalelab.board.attachment.application.validator.JpegFileValidator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

public class JpegFileValidatorTest {

    private static final String VALID_JPEG_PATH = "/images/jpeg/고양이 JPEG.jpg";
    private static final int MAX_IMAGE_SIZE_BYTES = 15 * 1024 * 1024;



    private final JpegFileValidator validator = new JpegFileValidator();

    @ParameterizedTest
    @ValueSource(strings = {"jpg", "jpeg"})
    @DisplayName("jpg와 jpeg 확장자를 지원한다")
    void supportsJpegExtensions(String extension) {
        assertTrue(validator.supports(extension));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"png", "gif", "pdf", ""})
    @DisplayName("JPEG 이외의 확장자는 지원하지 않는다")
    void doesNotSupportOtherExtensions(String extension) {
        assertFalse(validator.supports(extension));
    }

    @Test
    @DisplayName("테스트 리소스의 정상 JPEG 파일은 검증을 통과한다")
    void acceptsValidJpegResource() throws IOException {
        // given
        try (InputStream input = getClass().getResourceAsStream(VALID_JPEG_PATH)) {
            assertNotNull(input, "테스트 JPEG 파일이 없습니다: " + VALID_JPEG_PATH);

            // when & then
            assertDoesNotThrow(() -> validator.validate(input, "image/jpeg"));
        }
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"image/png", "image/jpg", "application/octet-stream", ""})
    @DisplayName("신고 MIME이 image/jpeg가 아니면 거부한다")
    void rejectsMismatchedContentType(String contentType) throws IOException {
        // given
        byte[] content = createJpeg(1, 1);

        // when & then
        AttachmentException exception = assertThrows(AttachmentException.class,
                () -> validator.validate(new ByteArrayInputStream(content), contentType));

        assertEquals(AttachmentErrorCode.INVALID_CONTENT_TYPE, exception.getErrorCode());
    }

    @Test
    @DisplayName("빈 파일은 거부한다") //이거 이미 공통모듈에서 검증하는지 확인.
    void rejectsEmptyFile() {
        // when & then
        AttachmentException exception = assertThrows(AttachmentException.class,
                () -> validate(new byte[0]));

        assertEquals(AttachmentErrorCode.FILE_SIZE_LIMIT_EXCEEDED, exception.getErrorCode());
    }

    @Test
    @DisplayName("파일 크기가 15MiB이면 허용한다")
    void acceptsMaximumFileSize() throws IOException {
        // given: JPEG 종료 마커 뒤에 패딩을 추가해 크기만 경계값에 맞춘다.
        byte[] content = Arrays.copyOf(createJpeg(1, 1), MAX_IMAGE_SIZE_BYTES);

        // when & then
        assertDoesNotThrow(() -> validate(content));
    }

    @Test
    @DisplayName("파일 크기가 15MiB를 1바이트 초과하면 거부한다")
    void rejectsFileAboveMaximumSize() throws IOException {
        // given
        byte[] content = Arrays.copyOf(createJpeg(1, 1), MAX_IMAGE_SIZE_BYTES + 1);

        // when & then
        AttachmentException exception = assertThrows(AttachmentException.class,
                () -> validate(content));

        assertEquals(AttachmentErrorCode.FILE_SIZE_LIMIT_EXCEEDED, exception.getErrorCode());
    }

    @Test
    @DisplayName("JPEG 시그니처가 아닌 파일은 거부한다")
    void rejectsInvalidSignature() {
        // given: PNG의 시작 바이트
        byte[] content = {(byte) 0x89, 0x50, 0x4E, 0x47};

        // when & then
        AttachmentException exception = assertThrows(AttachmentException.class,
                () -> validate(content));

        assertEquals(AttachmentErrorCode.INVALID_FILE_CONTENT, exception.getErrorCode());
    }

    @Test
    @DisplayName("JPEG 시그니처를 읽을 수 없는 1바이트 파일은 거부한다")
    void rejectsIncompleteSignature() {
        // given
        byte[] content = {(byte) 0xFF};

        // when & then
        AttachmentException exception = assertThrows(AttachmentException.class,
                () -> validate(content));

        assertEquals(AttachmentErrorCode.INVALID_FILE_CONTENT, exception.getErrorCode());
    }

    @Test
    @DisplayName("시그니처는 있지만 이미지 크기를 읽을 수 없으면 거부한다")
    void rejectsUnreadableDimensions() {
        // given: 시작 및 종료 마커만 있고 이미지 헤더가 없다.
        byte[] content = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xD9};

        // when & then
        AttachmentException exception = assertThrows(AttachmentException.class,
                () -> validate(content));

        assertEquals(AttachmentErrorCode.INVALID_FILE_CONTENT, exception.getErrorCode());
        assertInstanceOf(IOException.class, exception.getCause());
    }

    @ParameterizedTest
    @CsvSource({"8193, 1", "1, 8193", "5000, 2501"})
    @DisplayName("가로·세로 또는 총 픽셀 수 제한을 초과하면 거부한다")
    void rejectsExcessiveDimensions(int width, int height) throws IOException {
        // given
        byte[] content = createJpeg(width, height);

        // when & then
        AttachmentException exception = assertThrows(AttachmentException.class,
                () -> validate(content));

        assertEquals(AttachmentErrorCode.INVALID_FILE_CONTENT, exception.getErrorCode());
    }

    @ParameterizedTest
    @CsvSource({"8192, 1", "1, 8192", "5000, 2500"})
    @DisplayName("가로·세로 또는 총 픽셀 수가 제한값과 같으면 허용한다")
    void acceptsDimensionsAtLimits(int width, int height) throws IOException {
        // given
        byte[] content = createJpeg(width, height);

        // when & then
        assertDoesNotThrow(() -> validate(content));
    }

    @Test
    @DisplayName("크기를 읽을 수 있어도 이미지 디코딩에 실패하면 거부한다")
    void rejectsDecodingFailure() throws IOException {
        // given: 첫 색상 성분이 존재하지 않는 양자화 테이블 3을 참조하도록 손상시킨다.
        byte[] content = createJpeg(1, 1);
        int frame = findJpegSegment(content, 0xC0);
        content[frame + 12] = 3;
        assertReadableDimensions(content, 1, 1);

        // when & then
        AttachmentException exception = assertThrows(AttachmentException.class,
                () -> validate(content));

        assertEquals(AttachmentErrorCode.INVALID_FILE_CONTENT, exception.getErrorCode());
        assertInstanceOf(IOException.class, exception.getCause());
    }

    @Test
    @DisplayName("해상도 제한은 이미지 디코딩 전에 검사한다")
    void checksDimensionsBeforeDecoding() throws IOException {
        // given: 디코딩도 실패하지만, 가로 제한 초과 오류가 먼저 발생해야 한다.
        byte[] content = createJpeg(8193, 1);
        int frame = findJpegSegment(content, 0xC0);
        content[frame + 12] = 3;
        assertReadableDimensions(content, 8193, 1);

        // when & then
        AttachmentException exception = assertThrows(AttachmentException.class,
                () -> validate(content));

        assertEquals(AttachmentErrorCode.INVALID_FILE_CONTENT, exception.getErrorCode());
    }

    @Test
    @DisplayName("reset을 지원하지 않는 스트림도 검증하고 호출자의 스트림을 닫지 않는다")
    void acceptsNonResettableStreamAndLeavesItOpen() throws IOException {
        // given
        boolean[] closed = {false};
        InputStream input = new FilterInputStream(new ByteArrayInputStream(createJpeg(1, 1))) {
            @Override
            public boolean markSupported() {
                return false;
            }

            @Override
            public void reset() throws IOException {
                throw new IOException("reset unsupported");
            }

            @Override
            public void close() throws IOException {
                closed[0] = true;
                super.close();
            }
        };

        // when & then
        try (input) {
            assertDoesNotThrow(() -> validator.validate(input, "image/jpeg"));
            assertFalse(closed[0]);
        }
    }

    @Test
    @DisplayName("원본 읽기에 실패하면 원인 예외를 유지한다")
    void preservesReadFailureCause() {
        // given
        IOException failure = new IOException("read failed");
        InputStream input = new InputStream() {
            @Override
            public int read() throws IOException {
                throw failure;
            }
        };

        // when & then
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> validator.validate(input, "image/jpeg"));

        assertSame(failure, exception.getCause());
    }

    private void validate(byte[] content) {
        validator.validate(new ByteArrayInputStream(content), "image/jpeg");
    }

    // 경계값 테스트용 JPEG는 외부 파일 대신 테스트에서 직접 생성한다.
    private byte[] createJpeg(int width, int height) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        try {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            assertTrue(ImageIO.write(image, "jpeg", output));
            return output.toByteArray();
        } finally {
            image.flush();
        }
    }

    // ImageIO가 생성한 JPEG의 헤더를 세그먼트 길이에 따라 순회한다.
    private int findJpegSegment(byte[] content, int marker) {
        int offset = 2; // SOI 마커 다음부터 시작
        while (offset + 3 < content.length) {
            assertEquals(0xFF, content[offset] & 0xFF, "JPEG 헤더 마커가 필요합니다.");
            int currentMarker = content[offset + 1] & 0xFF;
            if (currentMarker == marker) {
                return offset;
            }
            if (currentMarker == 0xDA || currentMarker == 0xD9) {
                break;
            }
            int length = ((content[offset + 2] & 0xFF) << 8) | (content[offset + 3] & 0xFF);
            assertTrue(length >= 2, "JPEG 세그먼트 길이가 유효해야 합니다.");
            offset += 2 + length;
        }
        throw new AssertionError("JPEG 세그먼트를 찾을 수 없습니다: " + marker);
    }

    // 손상 데이터가 크기 검사까지는 통과한다는 전제를 확인한다.
    private void assertReadableDimensions(byte[] content, int width, int height) throws IOException {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(content))) {
            ImageReader reader = ImageIO.getImageReadersByFormatName("JPEG").next();
            try {
                reader.setInput(input, true, true);
                assertEquals(width, reader.getWidth(0));
                assertEquals(height, reader.getHeight(0));
            } finally {
                reader.dispose();
            }
        }
    }
}
