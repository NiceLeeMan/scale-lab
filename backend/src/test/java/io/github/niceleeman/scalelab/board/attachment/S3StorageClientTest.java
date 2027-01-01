package io.github.niceleeman.scalelab.board.attachment;

import io.github.niceleeman.scalelab.board.attachment.domain.AttachmentErrorCode;
import io.github.niceleeman.scalelab.board.attachment.domain.AttachmentException;
import io.github.niceleeman.scalelab.board.attachment.infra.storage.S3StorageClient;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.net.URI;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;

class S3StorageClientTest {

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    @DisplayName("원본 메타데이터 또는 내용 조회의 404를 원본 없음 코드로 변환한다")
    void returnsUploadedFileNotFound(boolean metadata) {
        S3Client client = mock(S3Client.class);
        S3Exception failure = (S3Exception) S3Exception.builder().statusCode(404).build();
        if (metadata) {
            when(client.headObject(any(HeadObjectRequest.class))).thenThrow(failure);
        } else {
            when(client.getObject(any(GetObjectRequest.class))).thenThrow(failure);
        }
        S3StorageClient storage = new S3StorageClient(client, mock(S3Presigner.class), "test");

        AttachmentException exception = assertThrows(AttachmentException.class, () -> {
            if (metadata) storage.getObjectMetadata("uploads/test");
            else storage.getObjectContent("uploads/test");
        });

        assertEquals(AttachmentErrorCode.UPLOADED_FILE_NOT_FOUND, exception.getErrorCode());
        assertSame(failure, exception.getCause());
    }

    @Test
    @DisplayName("원본 조회의 다른 S3 오류는 기존 예외 그대로 전달한다")
    void preservesOtherStorageErrors() {
        S3Client client = mock(S3Client.class);
        S3Exception failure = (S3Exception) S3Exception.builder().statusCode(503).build();
        when(client.headObject(any(HeadObjectRequest.class))).thenThrow(failure);
        when(client.getObject(any(GetObjectRequest.class))).thenThrow(failure);
        S3StorageClient storage = new S3StorageClient(client, mock(S3Presigner.class), "test");

        assertSame(failure, assertThrows(S3Exception.class, () -> storage.getObjectMetadata("uploads/test")));
        assertSame(failure, assertThrows(S3Exception.class, () -> storage.getObjectContent("uploads/test")));
    }

    @Test
    @DisplayName("S3 객체를 조회하지 않고 5분 동안 유효한 첨부파일 접근 URL을 만든다")
    void createsSignedAttachmentUrlWithoutReadingTheObject() {
        S3Client s3Client = mock(S3Client.class);

        try (S3Presigner presigner = S3Presigner.builder()
                .region(Region.AP_NORTHEAST_2)
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create("test-access-key", "test-secret-key")
                ))
                .build()) {
            S3StorageClient storageClient = new S3StorageClient(s3Client, presigner, "scale-lab-test");
            URI accessUrl = URI.create(storageClient.createAttachmentAccessUrl("files/sample image.png"));

            assertEquals("https", accessUrl.getScheme());
            assertEquals("scale-lab-test.s3.ap-northeast-2.amazonaws.com", accessUrl.getHost());
            assertEquals("/files/sample%20image.png", accessUrl.getRawPath());
            assertTrue(accessUrl.getRawQuery().contains("X-Amz-Expires=300"));
            assertTrue(accessUrl.getRawQuery().contains("X-Amz-Signature="));
        }

        verifyNoInteractions(s3Client);
    }
}
