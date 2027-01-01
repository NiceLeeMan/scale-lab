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
import java.util.Arrays;
import java.util.Iterator;

@Component
public class PngFileValidator implements FileFormatValidator {

    private static final int MAX_IMAGE_SIZE_BYTES = 15 * 1024 * 1024;
    private static final int MAX_WIDTH = 8_192;
    private static final int MAX_HEIGHT = 8_192;
    private static final long MAX_PIXEL_COUNT = 12_500_000L;

    private static final byte[] PNG_SIGNATURE = {
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    };

    @Override
    public boolean supports(String extension) {
        return "png".equals(extension);
    }

    @Override
    public void validate(InputStream inputStream, String declaredContentType) {
        validateContentType(declaredContentType);

        try {
            byte[] content = readWithinSizeLimit(inputStream);

            // 각 검증이 파일의 첫 바이트부터 읽도록 새 스트림을 사용한다.
            validateSignature(new ByteArrayInputStream(content));
            validateDimensions(new ByteArrayInputStream(content));
            validateDecoding(new ByteArrayInputStream(content));
        } catch (IIOException e) {
            throw new AttachmentException(AttachmentErrorCode.INVALID_FILE_CONTENT, e);
        } catch (IOException e) {
            throw new IllegalArgumentException("PNG 파일을 읽거나 디코딩할 수 없습니다.", e);
        }
    }

    private void validateContentType(String declaredContentType) {
        if (!"image/png".equals(declaredContentType)) {
            throw new AttachmentException(AttachmentErrorCode.INVALID_CONTENT_TYPE);
        }
    }

    private byte[] readWithinSizeLimit(InputStream inputStream) throws IOException {
        // 제한 초과 여부를 판별하기 위해 최대 크기보다 한 바이트 더 읽는다.
        byte[] content = inputStream.readNBytes(MAX_IMAGE_SIZE_BYTES + 1);

        if (content.length == 0 || content.length > MAX_IMAGE_SIZE_BYTES) {
            throw new AttachmentException(AttachmentErrorCode.FILE_SIZE_LIMIT_EXCEEDED);
        }

        return content;
    }

    private void validateSignature(InputStream inputStream) throws IOException {
        byte[] signature = inputStream.readNBytes(PNG_SIGNATURE.length);

        if (!Arrays.equals(signature, PNG_SIGNATURE)) {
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

        if (width > MAX_WIDTH
                || height > MAX_HEIGHT
                || pixelCount > MAX_PIXEL_COUNT) {
            throw new AttachmentException(AttachmentErrorCode.INVALID_FILE_CONTENT);
        }
    }

    private ImageDimensions readDimensions(InputStream inputStream) throws IOException {
        try (ImageInputStream imageInput = ImageIO.createImageInputStream(inputStream)) {
            if (imageInput == null) {
                throw new IllegalArgumentException("이미지 입력을 생성할 수 없습니다.");
            }

            Iterator<ImageReader> readers = ImageIO.getImageReadersByFormatName("PNG");

            if (!readers.hasNext()) {
                throw new IllegalStateException("PNG 리더를 사용할 수 없습니다.");
            }

            ImageReader reader = readers.next();

            try {
                reader.setInput(imageInput);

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
    }

    private BufferedImage decodeImage(InputStream inputStream) throws IOException {
        return ImageIO.read(inputStream);
    }
}
