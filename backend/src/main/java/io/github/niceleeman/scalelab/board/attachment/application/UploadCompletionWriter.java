package io.github.niceleeman.scalelab.board.attachment.application;

import io.github.niceleeman.scalelab.board.attachment.api.dto.UploadCompletedResponse;
import io.github.niceleeman.scalelab.board.attachment.domain.AttachmentErrorCode;
import io.github.niceleeman.scalelab.board.attachment.domain.AttachmentException;
import io.github.niceleeman.scalelab.board.attachment.domain.FileType;
import io.github.niceleeman.scalelab.board.attachment.infra.persist.entity.Attachment;
import io.github.niceleeman.scalelab.board.attachment.infra.persist.entity.UploadRequest;
import io.github.niceleeman.scalelab.board.attachment.infra.persist.repository.AttachmentRepository;
import io.github.niceleeman.scalelab.board.attachment.infra.persist.repository.UploadRequestRepository;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

@Service
public class UploadCompletionWriter {

    private final UploadRequestRepository uploadRequestRepository;
    private final AttachmentRepository attachmentRepository;

    public UploadCompletionWriter(UploadRequestRepository uploadRequestRepository,
                                  AttachmentRepository attachmentRepository) {
        this.uploadRequestRepository = uploadRequestRepository;
        this.attachmentRepository = attachmentRepository;
    }

    @Transactional
    public UploadCompletedResponse markCompletedAndRegisterAttachment(Long uploadRequestId) {
        UploadRequest uploadRequest = uploadRequestRepository.findById(uploadRequestId)
                .orElseThrow(() -> new AttachmentException(AttachmentErrorCode.UPLOAD_REQUEST_NOT_FOUND));
        uploadRequest.markCompleted();

        Attachment attachment = new Attachment(
                uploadRequest.getUploadRequestId(),
                uploadRequest.getUserId(),
                uploadRequest.getOriginalFilename(),
                uploadRequest.getStorageKey(),
                FileType.IMAGE,
                uploadRequest.getDeclaredContentType(),
                uploadRequest.getDeclaredSizeBytes()
        );

        Attachment savedAttachment = attachmentRepository.save(attachment);
        return new UploadCompletedResponse(savedAttachment.getFileId());
    }
}
