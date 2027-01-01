package io.github.niceleeman.scalelab.board.attachment.application.validator;

import io.github.niceleeman.scalelab.board.attachment.domain.AttachmentErrorCode;
import io.github.niceleeman.scalelab.board.attachment.domain.AttachmentException;
import org.springframework.stereotype.Component;

import javax.imageio.ImageIO;
import javax.imageio.IIOException;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Iterator;

@Component
public class JpegFileValidator implements FileFormatValidator {

    private static final int MAX_IMAGE_SIZE_BYTES = 15 * 1024 * 1024;
    private static final int MAX_WIDTH = 8_192;
    private static final int MAX_HEIGHT = 8_192;
    private static final long MAX_PIXEL_COUNT = 12_500_000L;

    @Override
    public boolean supports(String extension) {
        return "jpg".equals(extension) || "jpeg".equals(extension);
    }

    @Override
    public void validate(InputStream inputStream, String declaredContentType) {
        validateContentType(declaredContentType);

        try {
            byte[] content = readWithinSizeLimit(inputStream);

            // 각 검증이 원본의 처음부터 읽도록 별도의 스트림을 사용한다.
            validateSignature(new ByteArrayInputStream(content));
            validateDimensions(new ByteArrayInputStream(content));
            validateDecoding(new ByteArrayInputStream(content));
        } catch (IIOException e) {
            throw new AttachmentException(AttachmentErrorCode.INVALID_FILE_CONTENT, e);
        } catch (IOException e) {
            throw new IllegalArgumentException("JPEG 파일을 읽거나 디코딩할 수 없습니다.", e);
        }
    }

    private void validateContentType(String declaredContentType) {
        if (!"image/jpeg".equals(declaredContentType)) {
            throw new AttachmentException(AttachmentErrorCode.INVALID_CONTENT_TYPE);
        }
    }

    private byte[] readWithinSizeLimit(InputStream inputStream) throws IOException {
        // 무제한으로 읽지 않고, 제한 초과 여부를 판별할 한 바이트까지만 읽는다.
        byte[] content = inputStream.readNBytes(MAX_IMAGE_SIZE_BYTES + 1);
        if (content.length == 0 || content.length > MAX_IMAGE_SIZE_BYTES) {
            throw new AttachmentException(AttachmentErrorCode.FILE_SIZE_LIMIT_EXCEEDED);
        }
        return content;
    }

    private void validateSignature(InputStream inputStream) throws IOException {
        byte[] signature = inputStream.readNBytes(2);

        if (signature.length < 2
                || (signature[0] & 0xFF) != 0xFF
                || (signature[1] & 0xFF) != 0xD8) {
            throw new AttachmentException(AttachmentErrorCode.INVALID_FILE_CONTENT);
        }
    }

    private void validateDimensions(InputStream inputStream) throws IOException {
        ImageDimensions dimensions = readDimensions(inputStream);

        int width = dimensions.width();
        int height = dimensions.height();

        if (width <= 0 || height <= 0) {
            throw new AttachmentException(AttachmentErrorCode.INVALID_FILE_CONTENT);
        }

        long pixelCount = (long) width * height;

        // 현재는 제한 초과 이미지를 거부한다.
        if (width > MAX_WIDTH
                || height > MAX_HEIGHT
                || pixelCount > MAX_PIXEL_COUNT) {
            throw new AttachmentException(AttachmentErrorCode.INVALID_FILE_CONTENT);
        }
    }

    private ImageDimensions readDimensions(InputStream inputStream) throws IOException {
        try (ImageInputStream imageInput =
                     ImageIO.createImageInputStream(inputStream)) {

            if (imageInput == null) {
                throw new IllegalArgumentException("이미지 입력을 생성할 수 없습니다.");
            }

            Iterator<ImageReader> readers =
                    ImageIO.getImageReadersByFormatName("JPEG");

            if (!readers.hasNext()) {
                throw new IllegalStateException("JPEG 리더를 사용할 수 없습니다.");
            }

            ImageReader reader = readers.next();

            try {
                reader.setInput(imageInput, true, true);

                return new ImageDimensions(
                        reader.getWidth(0),
                        reader.getHeight(0)
                );
            } finally {
                reader.dispose();
            }
        }
    }

    private void validateDecoding(InputStream inputStream) throws IOException {
        BufferedImage image = decodeImage(inputStream);

        if (image == null) {
            throw new AttachmentException(AttachmentErrorCode.INVALID_FILE_CONTENT);
        }

        // 검증 목적이므로 복원한 이미지는 사용 후 정리한다.
        image.flush();
    }

    private BufferedImage decodeImage(InputStream inputStream) throws IOException {
        return ImageIO.read(inputStream);
    }
}
