package io.github.niceleeman.scalelab.board.attachment.b;

import io.github.niceleeman.scalelab.board.attachment.api.dto.UploadCompletedResponse;
import io.github.niceleeman.scalelab.board.attachment.application.AttachmentUploadService;
import io.github.niceleeman.scalelab.board.attachment.domain.UploadRequestStatus;
import io.github.niceleeman.scalelab.board.attachment.infra.persist.entity.Attachment;
import io.github.niceleeman.scalelab.board.attachment.infra.persist.entity.UploadRequest;
import io.github.niceleeman.scalelab.board.attachment.infra.persist.repository.AttachmentRepository;
import io.github.niceleeman.scalelab.board.attachment.infra.persist.repository.UploadRequestRepository;
import io.github.niceleeman.scalelab.board.attachment.infra.storage.S3StorageClient;
import io.github.niceleeman.scalelab.board.attachment.infra.storage.StoredObjectMetadata;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.xmlunit.builder.Input;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.OffsetDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.when;

@SpringBootTest
@MockitoBean(types = {S3Client.class, S3Presigner.class})
public class UploadCompletionIntegrationTest {

    @Autowired
    private AttachmentRepository attachmentRepository;

    @Autowired
    private AttachmentUploadService attachmentUploadService;

    @Autowired
    private UploadRequestRepository uploadRequestRepository;

    @MockitoBean
    private S3StorageClient s3StorageClient;

    @Test
    @DisplayName("정상 PNG의 업로드 요청을 완료 처리하고 파일 정보를 DB에 저장한다")
    void completesUploadAndRegistersFileForValidPng() throws IOException {
        // given: 정상 PNG와 같은 저장 키를 사용하는 업로드 요청을 준비한다.
        UploadRequest uploadRequest = preparePngUpload();
        Long uploadRequestId = uploadRequest.getUploadRequestId();

        Long fileId = null;
        try {
            // when: 업로드 완료를 요청한다.
            UploadCompletedResponse response = attachmentUploadService.completeUpload(uploadRequest.getUserId(), uploadRequestId);
            fileId = response.fileId();

            // then: 완료 상태와 첨부파일을 DB에서 다시 조회한다.
            assertNotNull(fileId);
            UploadRequest completedRequest = uploadRequestRepository.findById(uploadRequestId).orElseThrow();
            Attachment savedAttachment = attachmentRepository.findById(fileId).orElseThrow();

            assertEquals(UploadRequestStatus.COMPLETED, completedRequest.getStatus());
            assertEquals(uploadRequestId, savedAttachment.getUploadRequestId());
        } finally {
            if (fileId != null) {
                attachmentRepository.deleteById(fileId);
            }
            uploadRequestRepository.deleteById(uploadRequestId);
        }
    }


    private UploadRequest preparePngUpload() throws IOException {
        // 업로드 요청에 사용할 소유자, 파일 정보, 저장 키와 기한의 기준 시각을 정한다.
        Long userId = 1L;
        String originalFilename = "고양이 PNG.png";
        String contentType = "image/png";
        String storageKey = "uploads/" + UUID.randomUUID();
        OffsetDateTime now = OffsetDateTime.now();

        // 테스트 PNG를 읽고 실제 파일 크기를 구한다.
        byte[] pngBytes;
        try (InputStream input
                     = getClass().getResourceAsStream("/images/png/" + originalFilename)) {
            assertNotNull(input, "테스트 PNG 파일을 찾을 수 없습니다.");
            pngBytes = input.readAllBytes();
        }
        long sizeBytes = pngBytes.length;

        // 같은 저장 키를 가진 PREPARED 상태의 업로드 요청을 DB에 저장한다.
        UploadRequest uploadRequest = uploadRequestRepository.save(new UploadRequest(
                userId, originalFilename, sizeBytes, contentType, storageKey,
                now.plusMinutes(5), now.plusMinutes(15)
        ));

        // S3에 PNG가 업로드된 상황을 재현하도록 같은 저장 키의 메타데이터와 원본 응답을 설정한다.
        when(s3StorageClient.getObjectMetadata(storageKey))
                .thenReturn(new StoredObjectMetadata(sizeBytes));
        when(s3StorageClient.getObjectContent(storageKey))
                .thenAnswer(invocation -> new ResponseInputStream<>(
                        GetObjectResponse.builder().contentLength(sizeBytes).build(),
                        new ByteArrayInputStream(pngBytes)
                ));

        return uploadRequest;
    }

    @Test
    @DisplayName("정상 JPEG의 업로드 요청을 완료 처리하고 파일 정보를 DB에 저장한다")
    void completesUploadAndRegistersFileForValidJpeg() throws IOException {

        UploadRequest uploadRequest = prepareJpegUpload();
        Long userId = uploadRequest.getUserId();
        Long uploadRequestId = uploadRequest.getUploadRequestId();

        Long fileId = null;
        try {
            UploadCompletedResponse response = attachmentUploadService.completeUpload(userId, uploadRequestId);
            fileId = response.fileId();

            assertNotNull(fileId);
            UploadRequest completedRequest = uploadRequestRepository.findById(uploadRequestId).orElseThrow();
            Attachment savedAttachment = attachmentRepository.findById(fileId).orElseThrow();

            assertEquals(UploadRequestStatus.COMPLETED, completedRequest.getStatus());
            assertEquals(uploadRequestId, savedAttachment.getUploadRequestId());
        } finally {
            if (fileId != null) {
                attachmentRepository.deleteById(fileId);
            }
            uploadRequestRepository.deleteById(uploadRequestId);
        }
    }

    private UploadRequest prepareJpegUpload() throws IOException {
        Long userId = 1L;
        String originalFilename = "고양이 JPEG.jpg";
        String contentType = "image/jpeg";
        String storageKey = "uploads/" + UUID.randomUUID();
        OffsetDateTime now = OffsetDateTime.now();

        // 테스트 JPEG를 읽고 실제 파일 크기를 구한다.
        byte[] jpegBytes;
        try (InputStream input = getClass().getResourceAsStream("/images/jpeg/" + originalFilename)) {
            assertNotNull(input, "테스트 JPEG 파일을 찾을 수 없습니다.");
            jpegBytes = input.readAllBytes();
        }
        long sizeBytes = jpegBytes.length;

        // 실제 파일 크기와 저장 키로 PREPARED 상태의 업로드 요청을 저장한다.
        UploadRequest uploadRequest = uploadRequestRepository.save(new UploadRequest(
                userId, originalFilename, sizeBytes, contentType, storageKey,
                now.plusMinutes(5), now.plusMinutes(15)
        ));

        // 같은 저장 키로 조회하면 업로드된 JPEG의 크기와 원본 스트림을 반환하도록 설정한다.
        when(s3StorageClient.getObjectMetadata(storageKey))
                .thenReturn(new StoredObjectMetadata(sizeBytes));
        when(s3StorageClient.getObjectContent(storageKey))
                .thenAnswer(invocation -> new ResponseInputStream<>(
                        GetObjectResponse.builder().contentLength(sizeBytes).build(),
                        new ByteArrayInputStream(jpegBytes)
                ));

        return uploadRequest;
    }



}
