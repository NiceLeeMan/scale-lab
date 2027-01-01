package io.github.niceleeman.scalelab.board.attachment.application.validator;

import io.github.niceleeman.scalelab.board.attachment.domain.FileType;
import io.github.niceleeman.scalelab.board.attachment.domain.AttachmentErrorCode;
import io.github.niceleeman.scalelab.board.attachment.domain.AttachmentException;
import io.github.niceleeman.scalelab.board.attachment.infra.persist.entity.UploadRequest;
import io.github.niceleeman.scalelab.board.attachment.infra.storage.S3StorageClient;
import io.github.niceleeman.scalelab.board.attachment.infra.storage.StoredObjectMetadata;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Locale;

/**
 * 업로드 완료 단계에서 S3에 저장된 실제 파일을 검증한다.
 *
 * <p>원본의 존재를 확인하고 실제 크기가 신고 크기와 일치하며 허용 범위에 드는지 검사한다.
 * 원본의 형식 검증은 해당 형식의 검증기에 맡긴다.
 */
@Component
public class UploadedFileValidator {

    private static final long MAX_IMAGE_SIZE_BYTES = 15L * 1024 * 1024;
    private static final long MAX_DOCUMENT_SIZE_BYTES = 20L * 1024 * 1024;
    private final S3StorageClient s3StorageClient;
    private final List<FileFormatValidator> fileFormatValidators;

    public UploadedFileValidator(S3StorageClient s3StorageClient, List<FileFormatValidator> fileFormatValidators) {
        this.s3StorageClient = s3StorageClient;
        this.fileFormatValidators = fileFormatValidators;
    }

    public void validateUploadForCompletion(UploadRequest uploadRequest) {
        validateCommon(uploadRequest);

        String filename = uploadRequest.getOriginalFilename();
        String extension = filename.substring(filename.lastIndexOf('.') + 1)
                .toLowerCase(Locale.ROOT);
        FileFormatValidator validator = findFormatValidator(extension);

        try (InputStream inputStream = s3StorageClient.getObjectContent(uploadRequest.getStorageKey())) {
            validator.validate(inputStream, uploadRequest.getDeclaredContentType());
        } catch (IOException e) {
            throw new UncheckedIOException("S3 원본 스트림을 닫지 못했습니다.", e);
        }
    }

    public void validateCommon(UploadRequest uploadRequest){

        // 1. 원본 존재 확인: 없으면 조회 메서드에서 예외 발생
        StoredObjectMetadata metadata =
                s3StorageClient.getObjectMetadata(uploadRequest.getStorageKey());

        long actualSizeBytes = metadata.sizeBytes();

        // 2. 신고 크기와 실제 크기 일치
        if (actualSizeBytes != uploadRequest.getDeclaredSizeBytes()) {
            throw new AttachmentException(AttachmentErrorCode.FILE_SIZE_MISMATCH);
        }

        // 3. 파일 종류별 용량 제한
        String filename = uploadRequest.getOriginalFilename();
        String extension = filename.substring(filename.lastIndexOf('.') + 1)
                .toLowerCase(Locale.ROOT);

        long maxSizeBytes = FileType.IMAGE.supportsExtension(extension)
                ? MAX_IMAGE_SIZE_BYTES
                : MAX_DOCUMENT_SIZE_BYTES;

        if (actualSizeBytes < 1 || actualSizeBytes > maxSizeBytes) {
            throw new AttachmentException(AttachmentErrorCode.FILE_SIZE_LIMIT_EXCEEDED);
        }
    }

    private FileFormatValidator findFormatValidator(String extension) {
        for (FileFormatValidator validator : fileFormatValidators) {
            if (validator.supports(extension)) {
                return validator;
            }
        }

        throw new AttachmentException(AttachmentErrorCode.UNSUPPORTED_FILE_EXTENSION);
    }
}
