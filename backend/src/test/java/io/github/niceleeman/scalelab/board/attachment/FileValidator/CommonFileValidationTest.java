package io.github.niceleeman.scalelab.board.attachment.FileValidator;

import io.github.niceleeman.scalelab.board.attachment.domain.AttachmentErrorCode;
import io.github.niceleeman.scalelab.board.attachment.domain.AttachmentException;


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
                .thenThrow(new AttachmentException(AttachmentErrorCode.UPLOADED_FILE_NOT_FOUND));

        // when & then
        assertThrows(
                AttachmentException.class,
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
        AttachmentException exception = assertThrows(
                AttachmentException.class,
                () -> uploadedFileValidator.validateCommon(uploadRequest)
        );

        assertEquals(AttachmentErrorCode.FILE_SIZE_MISMATCH, exception.getErrorCode());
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
        AttachmentException exception = assertThrows(
                AttachmentException.class,
                () -> uploadedFileValidator.validateCommon(request)
        );

        assertEquals(AttachmentErrorCode.FILE_SIZE_LIMIT_EXCEEDED, exception.getErrorCode());
    }

    @Test
    @DisplayName("완료 검증기가 없는 확장자는 기존 확장자 오류 코드로 거부한다")
    void rejectsUnsupportedFormatForCompletion() {
        when(s3StorageClient.getObjectMetadata(uploadRequest.getStorageKey()))
                .thenReturn(new StoredObjectMetadata(uploadRequest.getDeclaredSizeBytes()));

        AttachmentException exception = assertThrows(AttachmentException.class,
                () -> uploadedFileValidator.validateUploadForCompletion(uploadRequest));

        assertEquals(AttachmentErrorCode.UNSUPPORTED_FILE_EXTENSION, exception.getErrorCode());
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
