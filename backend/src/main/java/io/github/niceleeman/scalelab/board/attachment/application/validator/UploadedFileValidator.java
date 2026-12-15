package io.github.niceleeman.scalelab.board.attachment.application.validator;

import io.github.niceleeman.scalelab.board.attachment.domain.FileType;
import io.github.niceleeman.scalelab.board.attachment.infra.persist.entity.UploadRequest;
import io.github.niceleeman.scalelab.board.attachment.infra.storage.S3StorageClient;
import io.github.niceleeman.scalelab.board.attachment.infra.storage.StoredObjectMetadata;
import org.springframework.stereotype.Component;

import java.util.Locale;

@Component
public class UploadedFileValidator {

    private static final long MAX_IMAGE_SIZE_BYTES = 15L * 1024 * 1024;
    private static final long MAX_DOCUMENT_SIZE_BYTES = 20L * 1024 * 1024;
    private final S3StorageClient s3StorageClient;

    public UploadedFileValidator(S3StorageClient s3StorageClient) {
        this.s3StorageClient = s3StorageClient;
    }

    public void validateCommon(UploadRequest uploadRequest){

        // 1. 원본 존재 확인: 없으면 조회 메서드에서 예외 발생
        StoredObjectMetadata metadata =
                s3StorageClient.getObjectMetadata(uploadRequest.getStorageKey());

        long actualSizeBytes = metadata.sizeBytes();

        // 2. 신고 크기와 실제 크기 일치
        if (actualSizeBytes != uploadRequest.getDeclaredSizeBytes()) {
            throw new IllegalArgumentException(
                    "신고한 파일 크기와 실제 크기가 다릅니다.");
        }

        // 3. 파일 종류별 용량 제한
        String filename = uploadRequest.getOriginalFilename();
        String extension = filename.substring(filename.lastIndexOf('.') + 1)
                .toLowerCase(Locale.ROOT);

        long maxSizeBytes = FileType.IMAGE.supportsExtension(extension)
                ? MAX_IMAGE_SIZE_BYTES
                : MAX_DOCUMENT_SIZE_BYTES;

        if (actualSizeBytes < 1 || actualSizeBytes > maxSizeBytes) {
            throw new IllegalArgumentException(
                    "파일 크기가 허용 범위를 벗어났습니다.");
        }

        // 4. 이후 형식별 검증기 호출 추가



    }
}
