package io.github.niceleeman.scalelab.board.attachment.FileValidator;

import io.github.niceleeman.scalelab.board.attachment.domain.AttachmentErrorCode;
import io.github.niceleeman.scalelab.board.attachment.domain.AttachmentException;

import io.github.niceleeman.scalelab.board.attachment.application.validator.PngFileValidator;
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
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.zip.CRC32;

import static org.junit.jupiter.api.Assertions.*;

public class PngFileValidatorTest {

    private static final String VALID_PNG_PATH = "/images/png/고양이 PNG.png";
    private static final int MAX_IMAGE_SIZE_BYTES = 15 * 1024 * 1024;
    private static final byte[] PNG_SIGNATURE = {
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    };

    private final PngFileValidator validator = new PngFileValidator();

    @Test
    @DisplayName("png 확장자를 지원한다")
    void supportsPngExtension() {
        assertTrue(validator.supports("png"));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"jpg", "jpeg", "gif", "pdf", ""})
    @DisplayName("PNG 이외의 확장자는 지원하지 않는다")
    void doesNotSupportOtherExtensions(String extension) {
        assertFalse(validator.supports(extension));
    }

    @Test
    @DisplayName("테스트 리소스의 정상 PNG 파일은 검증을 통과한다")
    void acceptsValidPngResource() throws IOException {
        // given
        try (InputStream input = getClass().getResourceAsStream(VALID_PNG_PATH)) {
            assertNotNull(input, "테스트 PNG 파일이 없습니다: " + VALID_PNG_PATH);

            // when & then
            assertDoesNotThrow(() -> validator.validate(input, "image/png"));
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {BufferedImage.TYPE_INT_ARGB, BufferedImage.TYPE_BYTE_INDEXED})
    @DisplayName("알파 채널 또는 팔레트를 사용하는 PNG도 허용한다")
    void acceptsAlphaAndIndexedPng(int imageType) throws IOException {
        // given
        byte[] content = createPng(1, 1, imageType);

        // when & then
        assertDoesNotThrow(() -> validate(content));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"image/jpeg", "image/gif", "application/octet-stream", ""})
    @DisplayName("신고 MIME이 image/png가 아니면 거부한다")
    void rejectsMismatchedContentType(String contentType) throws IOException {
        // given
        byte[] content = createPng(1, 1);

        // when & then
        AttachmentException exception = assertThrows(AttachmentException.class,
                () -> validator.validate(new ByteArrayInputStream(content), contentType));

        assertEquals(AttachmentErrorCode.INVALID_CONTENT_TYPE, exception.getErrorCode());
    }

    @Test
    @DisplayName("빈 파일은 거부한다")
    void rejectsEmptyFile() {
        // when & then
        AttachmentException exception = assertThrows(AttachmentException.class,
                () -> validate(new byte[0]));

        assertEquals(AttachmentErrorCode.FILE_SIZE_LIMIT_EXCEEDED, exception.getErrorCode());
    }

    @Test
    @DisplayName("파일 크기가 15MiB이면 허용한다")
    void acceptsMaximumFileSize() throws IOException {
        // given: IEND 청크 뒤에 패딩을 추가해 파일 크기만 경계값에 맞춘다.
        byte[] content = Arrays.copyOf(createPng(1, 1), MAX_IMAGE_SIZE_BYTES);

        // when & then
        assertDoesNotThrow(() -> validate(content));
    }

    @Test
    @DisplayName("파일 크기가 15MiB를 1바이트 초과하면 거부한다")
    void rejectsFileAboveMaximumSize() throws IOException {
        // given
        byte[] content = Arrays.copyOf(createPng(1, 1), MAX_IMAGE_SIZE_BYTES + 1);

        // when & then
        AttachmentException exception = assertThrows(AttachmentException.class,
                () -> validate(content));

        assertEquals(AttachmentErrorCode.FILE_SIZE_LIMIT_EXCEEDED, exception.getErrorCode());
    }

    @Test
    @DisplayName("PNG가 아닌 JPEG 시그니처는 거부한다")
    void rejectsOtherFormatSignature() {
        // given
        byte[] content = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xD9};

        // when & then
        AttachmentException exception = assertThrows(AttachmentException.class,
                () -> validate(content));

        assertEquals(AttachmentErrorCode.INVALID_FILE_CONTENT, exception.getErrorCode());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 2, 3, 4, 5, 6, 7})
    @DisplayName("PNG 시그니처의 어느 바이트라도 다르면 거부한다")
    void rejectsInvalidSignature(int index) throws IOException {
        // given
        byte[] content = createPng(1, 1);
        content[index] ^= 0x01;

        // when & then
        AttachmentException exception = assertThrows(AttachmentException.class,
                () -> validate(content));

        assertEquals(AttachmentErrorCode.INVALID_FILE_CONTENT, exception.getErrorCode());
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4, 5, 6, 7})
    @DisplayName("PNG 시그니처가 8바이트보다 짧으면 거부한다")
    void rejectsIncompleteSignature(int length) {
        // given
        byte[] content = Arrays.copyOf(PNG_SIGNATURE, length);

        // when & then
        AttachmentException exception = assertThrows(AttachmentException.class,
                () -> validate(content));

        assertEquals(AttachmentErrorCode.INVALID_FILE_CONTENT, exception.getErrorCode());
    }

    @Test
    @DisplayName("시그니처는 있지만 이미지 크기를 읽을 수 없으면 거부한다")
    void rejectsUnreadableDimensions() {
        // given: PNG 시그니처만 있고 IHDR 청크가 없다.
        byte[] content = PNG_SIGNATURE.clone();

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
        byte[] content = createPng(width, height);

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
        byte[] content = createPng(width, height);

        // when & then
        assertDoesNotThrow(() -> validate(content));
    }

    @Test
    @DisplayName("크기를 읽을 수 있어도 이미지 디코딩에 실패하면 거부한다")
    void rejectsDecodingFailure() throws IOException {
        // given: IHDR은 유지하고 IDAT의 압축 데이터만 손상시킨다.
        byte[] content = createPng(1, 1);
        corruptImageData(content);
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
        byte[] content = createPng(8193, 1);
        corruptImageData(content);
        assertReadableDimensions(content, 8193, 1);
        assertThrows(IOException.class, () -> ImageIO.read(new ByteArrayInputStream(content)));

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
        InputStream input = new FilterInputStream(new ByteArrayInputStream(createPng(1, 1))) {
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
            assertDoesNotThrow(() -> validator.validate(input, "image/png"));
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
                () -> validator.validate(input, "image/png"));

        assertEquals("PNG 파일을 읽거나 디코딩할 수 없습니다.", exception.getMessage());
        assertSame(failure, exception.getCause());
    }

    private void validate(byte[] content) {
        validator.validate(new ByteArrayInputStream(content), "image/png");
    }

    private byte[] createPng(int width, int height) throws IOException {
        return createPng(width, height, BufferedImage.TYPE_INT_RGB);
    }

    // 경계값 테스트용 PNG는 외부 파일 대신 테스트에서 직접 생성한다.
    private byte[] createPng(int width, int height, int imageType) throws IOException {
        BufferedImage image = new BufferedImage(width, height, imageType);
        try {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            assertTrue(ImageIO.write(image, "png", output));
            return output.toByteArray();
        } finally {
            image.flush();
        }
    }

    // zlib 헤더를 손상시키되 CRC는 갱신해 압축 데이터의 디코딩 실패를 만든다.
    private void corruptImageData(byte[] content) {
        int chunk = findPngChunk(content, "IDAT");
        int length = ByteBuffer.wrap(content, chunk, 4).getInt();
        assertTrue(length >= 2, "IDAT에 zlib 헤더가 있어야 합니다.");
        content[chunk + 8] = 0;
        content[chunk + 9] = 0;

        CRC32 crc = new CRC32();
        crc.update(content, chunk + 4, 4 + length);
        ByteBuffer.wrap(content, chunk + 8 + length, 4).putInt((int) crc.getValue());
    }

    // PNG 청크의 길이·타입·데이터·CRC 구조에 따라 다음 청크로 이동한다.
    private int findPngChunk(byte[] content, String type) {
        int offset = PNG_SIGNATURE.length;
        while (offset + 12 <= content.length) {
            int length = ByteBuffer.wrap(content, offset, 4).getInt();
            assertTrue(length >= 0 && length <= content.length - offset - 12,
                    "PNG 청크 길이가 유효해야 합니다.");
            String currentType = new String(content, offset + 4, 4, StandardCharsets.US_ASCII);
            if (type.equals(currentType)) {
                return offset;
            }
            offset += 12 + length;
        }
        throw new AssertionError("PNG 청크를 찾을 수 없습니다: " + type);
    }

    // 손상 데이터가 크기 검사까지는 통과한다는 전제를 확인한다.
    private void assertReadableDimensions(byte[] content, int width, int height) throws IOException {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(content))) {
            ImageReader reader = ImageIO.getImageReadersByFormatName("PNG").next();
            try {
                reader.setInput(input);
                assertEquals(width, reader.getWidth(0));
                assertEquals(height, reader.getHeight(0));
            } finally {
                reader.dispose();
            }
        }
    }
}
