package io.github.niceleeman.scalelab.board.attachment.FileValidator;


import io.github.niceleeman.scalelab.board.attachment.application.validator.UploadedFileValidator;
import io.github.niceleeman.scalelab.board.attachment.infra.persist.entity.UploadRequest;
import io.github.niceleeman.scalelab.board.attachment.infra.storage.S3StorageClient;
import io.github.niceleeman.scalelab.board.attachment.infra.storage.StoredObjectMetadata;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class CommonFileValidationTest {

    private UploadedFileValidator uploadedFileValidator;
    private S3StorageClient s3StorageClient;
    private UploadRequest uploadRequest;
    private static final long MAX_IMAGE_SIZE_BYTES = 15L * 1024 * 1024;

    @BeforeEach
    void setUp(){
        s3StorageClient = mock(S3StorageClient.class);
        uploadedFileValidator = new UploadedFileValidator(s3StorageClient, List.of());

        OffsetDateTime now = OffsetDateTime.now();

        uploadRequest = new UploadRequest(
                1L,
                "test.jpg",
                1024L,
                "image/jpeg",
                "uploads/test-file",
                now.plusMinutes(5),
                now.plusMinutes(10)
        );
    }


    @Test
    @DisplayName("원본이 존재하면 검증을 통과한다")
    void passesWhenObjectExists() {

        StoredObjectMetadata metadata = new StoredObjectMetadata(1024L);

        // given: 원본 조회가 성공하여 메타데이터를 반환한다
        when(s3StorageClient.getObjectMetadata(uploadRequest.getStorageKey()))
                .thenReturn(metadata);

        // when & then: 공통 검증을 실행해도 예외가 발생하지 않는다
        assertDoesNotThrow(
                () -> uploadedFileValidator.validateCommon(uploadRequest)
        );

    }

    @Test
    @DisplayName("원본이 존재하지 않으면 예외가 발생한다")
    void throwsWhenObjectDoesNotExist() {
        // given: 원본 조회 시 예외가 발생한다
        when(s3StorageClient.getObjectMetadata(uploadRequest.getStorageKey()))
                .thenThrow(new IllegalArgumentException(
                        "업로드된 원본이 존재하지 않습니다."
                ));

        // when & then
        assertThrows(
                IllegalArgumentException.class,
                () -> uploadedFileValidator.validateCommon(uploadRequest)
        );

    }

    @Test
    @DisplayName("신고 크기와 실제 크기가 일치하면 검증을 통과한다")
    void passesWhenDeclaredAndActualSizesMatch() {
        // given: 실제 크기를 신고 크기와 동일하게 설정한다
        long declaredSizeBytes = uploadRequest.getDeclaredSizeBytes();

        StoredObjectMetadata metadata = new StoredObjectMetadata(declaredSizeBytes);

        when(s3StorageClient.getObjectMetadata(uploadRequest.getStorageKey()))
                .thenReturn(metadata);

        //when & then
        assertDoesNotThrow(
                () -> uploadedFileValidator.validateCommon(uploadRequest)
        );
    }

    @Test
    @DisplayName("신고 크기와 실제 크기가 다르면 예외가 발생한다")
    void throwsWhenDeclaredAndActualSizesDiffer() {
        // given: 실제 크기를 신고 크기와 다르게 설정한다
        long actualSizeBytes = uploadRequest.getDeclaredSizeBytes() + 1L;

        StoredObjectMetadata metadata =
                new StoredObjectMetadata(actualSizeBytes);

        when(s3StorageClient.getObjectMetadata(uploadRequest.getStorageKey()))
                .thenReturn(metadata);

        // when & then
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> uploadedFileValidator.validateCommon(uploadRequest)
        );

        assertEquals(
                "신고한 파일 크기와 실제 크기가 다릅니다.",
                exception.getMessage()
        );
    }

    @Test
    @DisplayName("실제 크기가 허용 최대 크기 미만이면 검증을 통과한다")
    void passesWhenSizeIsBelowMaximum() {
        // given
        long sizeBytes = MAX_IMAGE_SIZE_BYTES - 1L;
        UploadRequest request = createRequestWithSize(sizeBytes);

        when(s3StorageClient.getObjectMetadata(request.getStorageKey()))
                .thenReturn(new StoredObjectMetadata(sizeBytes));

        // when & then
        assertDoesNotThrow(
                () -> uploadedFileValidator.validateCommon(request)
        );
    }

    @Test
    @DisplayName("실제 크기가 허용 최대 크기와 같으면 검증을 통과한다")
    void passesWhenSizeEqualsMaximum() {
        // given
        long sizeBytes = MAX_IMAGE_SIZE_BYTES;
        UploadRequest request = createRequestWithSize(sizeBytes);

        when(s3StorageClient.getObjectMetadata(request.getStorageKey()))
                .thenReturn(new StoredObjectMetadata(sizeBytes));

        // when & then
        assertDoesNotThrow(
                () -> uploadedFileValidator.validateCommon(request)
        );
    }

    @Test
    @DisplayName("실제 크기가 허용 최대 크기를 초과하면 예외가 발생한다")
    void throwsWhenSizeExceedsMaximum() {
        // given
        long sizeBytes = MAX_IMAGE_SIZE_BYTES + 1L;
        UploadRequest request = createRequestWithSize(sizeBytes);

        when(s3StorageClient.getObjectMetadata(request.getStorageKey()))
                .thenReturn(new StoredObjectMetadata(sizeBytes));

        // when & then
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> uploadedFileValidator.validateCommon(request)
        );

        assertEquals(
                "파일 크기가 허용 범위를 벗어났습니다.",
                exception.getMessage()
        );
    }

    // 기본 요청의 나머지 값은 유지하고, 신고 크기를 지정한 새 객체를 만든다.
    private UploadRequest createRequestWithSize(long sizeBytes) {
        return new UploadRequest(
                uploadRequest.getUserId(),
                uploadRequest.getOriginalFilename(),
                sizeBytes,
                uploadRequest.getDeclaredContentType(),
                uploadRequest.getStorageKey(),
                uploadRequest.getUploadExpiresAt(),
                uploadRequest.getCompleteBefore()
        );
    }


}
