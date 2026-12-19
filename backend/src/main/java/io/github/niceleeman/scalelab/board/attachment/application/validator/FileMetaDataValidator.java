package io.github.niceleeman.scalelab.board.attachment.application.validator;


import io.github.niceleeman.scalelab.board.attachment.api.dto.UploadPrepareRequest;
import io.github.niceleeman.scalelab.board.attachment.domain.FileType;
import org.springframework.http.InvalidMediaTypeException;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import java.util.Locale;


/**
 * 업로드 준비 단계에서 클라이언트가 신고한 파일 정보를 검증한다.
 *
 * <p>파일명, 확장자, MIME 표기, 신고 크기를 확인하고 앞뒤 공백을 제거한 파일명을 반환한다.
 */
@Component
public class FileMetaDataValidator {

    private static final int MIN_FILENAME_LENGTH = 1;
    private static final int MAX_FILENAME_LENGTH = 255;

    private static final long MIN_FILE_SIZE_BYTES = 1L;
    private static final long MAX_IMAGE_SIZE_BYTES = 5L * 1024 * 1024;
    private static final long MAX_DOCUMENT_SIZE_BYTES = 20L * 1024 * 1024;

    //파일 이름 검증
    private String validateFilename(String originalFilename) {
        String filename = originalFilename.strip();

        int length = filename.codePointCount(0, filename.length());

        //길이 검증
        if (length < MIN_FILENAME_LENGTH || length > MAX_FILENAME_LENGTH) {
            throw new IllegalArgumentException(
                    "파일명은 %d~%d자여야 합니다."
                            .formatted(MIN_FILENAME_LENGTH, MAX_FILENAME_LENGTH)
            );
        }

        //파일 명에 경로고분자
        if (filename.contains("/") || filename.contains("\\")) {
            throw new IllegalArgumentException("파일명에 경로 구분자를 사용할 수 없습니다.");
        }

        if (originalFilename.codePoints().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("파일명에 제어문자를 사용할 수 없습니다.");
        }

        return filename;
    }


    // 확장자 검증 및 파일 종류 분류
    private FileType validateExtension(String filename) {
        int dotIndex = filename.lastIndexOf('.');

        if (dotIndex <= 0 || dotIndex == filename.length() - 1) {
            throw new IllegalArgumentException("파일명과 확장자가 필요합니다.");
        }

        String extension = filename.substring(dotIndex + 1)
                .toLowerCase(Locale.ROOT);

        for (FileType fileType : FileType.values()) {
            if (fileType.supportsExtension(extension)) {
                return fileType;
            }
        }

        throw new IllegalArgumentException("허용하지 않는 확장자입니다.");
    }

    // 신고 MIME 타입의 형식 검증
    private void validateContentType(String contentType) {
        MediaType mediaType;

        try {
            mediaType = MediaType.parseMediaType(contentType);
        } catch (InvalidMediaTypeException e) {
            throw new IllegalArgumentException("유효하지 않은 MIME 타입입니다.", e);
        }

        if (mediaType.isWildcardType() || mediaType.isWildcardSubtype()) {
            throw new IllegalArgumentException("구체적인 MIME 타입이 필요합니다.");
        }
    }

    // 파일 종류별 크기 검증
    private void validateSize(FileType fileType, long sizeBytes) {
        long maxSizeBytes = switch (fileType) {
            case IMAGE -> MAX_IMAGE_SIZE_BYTES;
            case DOCUMENT -> MAX_DOCUMENT_SIZE_BYTES;
        };

        if (sizeBytes < MIN_FILE_SIZE_BYTES || sizeBytes > maxSizeBytes) {
            throw new IllegalArgumentException(
                    "파일 크기는 %d~%d바이트여야 합니다."
                            .formatted(MIN_FILE_SIZE_BYTES, maxSizeBytes)
            );
        }
    }

    // 전체 검증: 공백을 정리한 파일명을 반환
    public String validate(UploadPrepareRequest request) {
        String filename = validateFilename(request.originalFilename());
        FileType fileType = validateExtension(filename);

        validateContentType(request.contentType());
        validateSize(fileType, request.sizeBytes());

        return filename;
    }


}
