package io.github.niceleeman.scalelab.board.attachment;

import io.github.niceleeman.scalelab.board.attachment.infra.storage.S3StorageClient;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.net.URI;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

class S3StorageClientTest {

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
