package io.github.niceleeman.scalelab.board.attachment.b;

import io.github.niceleeman.scalelab.board.attachment.api.dto.UploadPrepareRequest;
import io.github.niceleeman.scalelab.board.attachment.api.dto.UploadPreparedResponse;
import io.github.niceleeman.scalelab.board.attachment.application.AttachmentUploadService;
import io.github.niceleeman.scalelab.board.attachment.infra.persist.entity.UploadRequest;
import io.github.niceleeman.scalelab.board.attachment.infra.persist.repository.UploadRequestRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertEquals;


@SpringBootTest
public class UploadPreparationIntegrationTest {


    @Autowired
    private final AttachmentUploadService attachmentUploadService;

    @Autowired
    private UploadRequestRepository uploadRequestRepository;


    public UploadPreparationIntegrationTest(AttachmentUploadService attachmentUploadService) {
        this.attachmentUploadService = attachmentUploadService;
    }

    @Test
    @DisplayName("업로드 준비 요청 정보를 DB에 저장한다")
    public void savesUploadRequestOnPreparation() {


        // given: 사용자와 정상 업로드 준비 요청을 준비한다
        Long userId = 1L;
        UploadPrepareRequest request = new UploadPrepareRequest(
                "저장할파일.png",
                1024,
                "image/png"
        );

        // when: 서비스의 업로드 준비 메소드를 호출한다
        UploadPreparedResponse response =
                attachmentUploadService.prepareUpload(userId, request);

        // then: DB에서 업로드 요청을 조회하고 저장된 값을 확인한다
        UploadRequest saved = uploadRequestRepository.findById(
                Long.valueOf(response.uploadRequestId())
        ).orElseThrow();

        assertEquals(userId, saved.getUserId());
        assertEquals(request.originalFilename(), saved.getOriginalFilename());
    }
}
