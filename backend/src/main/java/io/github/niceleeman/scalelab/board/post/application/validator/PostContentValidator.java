package io.github.niceleeman.scalelab.board.post.application.validator;

import io.github.niceleeman.scalelab.board.attachment.domain.AttachmentErrorCode;
import io.github.niceleeman.scalelab.board.attachment.domain.AttachmentException;
import io.github.niceleeman.scalelab.board.attachment.infra.persist.entity.Attachment;
import io.github.niceleeman.scalelab.board.attachment.infra.persist.repository.AttachmentRepository;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;

@Component
public class PostContentValidator {

    private static final int MAX_IMAGE_COUNT = 10;
    private static final long MAX_IMAGE_SIZE_BYTES = 5L * 1024 * 1024;

    public final AttachmentRepository attachmentRepository;

    public PostContentValidator(AttachmentRepository attachmentRepository) {
        this.attachmentRepository = attachmentRepository;
    }

    public List<Attachment> findAndValidateAttachments(
            Long userId,
            List<Long> fileIds
    ) {
        if (fileIds.isEmpty()) {
            return List.of();
        }

        List<Attachment> attachments =
                attachmentRepository.findAllById(fileIds);

        if (attachments.size() != fileIds.size()) {
            throw new IllegalArgumentException(
                    "존재하지 않는 첨부파일이 포함되어 있습니다."
            );
        }

        for (Attachment attachment : attachments) {
            if (attachment.getUserId() == null || !attachment.getUserId().equals(userId)) {
                throw new IllegalArgumentException(
                        "본인이 업로드한 첨부파일만 연결할 수 있습니다."
                );
            }

            if (attachment.getPostId() != null) {
                throw new IllegalStateException(
                        "이미 다른 게시글에 연결된 첨부파일입니다."
                );
            }
        }

        return attachments;
    }

    public void validateFinalAttachments(Long userId, Long postId, List<Long> fileIds,
                                         List<Attachment> attachments) {
        // 1. 요청한 파일 ID 목록에 중복이 없는지 확인한다.
        if (new HashSet<>(fileIds).size() != fileIds.size()) {
            throw new AttachmentException(AttachmentErrorCode.DUPLICATE_FILE_ID);
        }

        // 2. 요청한 파일이 모두 존재하는지 조회 결과 개수로 확인한다.
        if (attachments.size() != fileIds.size()) {
            throw new AttachmentException(AttachmentErrorCode.FILE_NOT_FOUND);
        }

        // 3. 유지할 이미지와 새 이미지를 합한 최종 개수가 제한 이내인지 확인한다.
        if (attachments.size() > MAX_IMAGE_COUNT) {
            throw new AttachmentException(AttachmentErrorCode.ATTACHMENT_LIMIT_EXCEEDED);
        }

        for (Attachment attachment : attachments) {
            // 4. 유지할 기존 첨부를 제외한 새 파일은 본인 소유이며 미연결 상태인지 확인한다.
            if (!postId.equals(attachment.getPostId())) {
                if (attachment.getUserId() == null || !attachment.getUserId().equals(userId)) {
                    throw new AttachmentException(AttachmentErrorCode.FILE_ACCESS_DENIED);
                }
                if (attachment.getPostId() != null) {
                    throw new AttachmentException(AttachmentErrorCode.FILE_NOT_ATTACHABLE);
                }
            }

            // 5. 최종 목록에 포함된 각 이미지의 파일 크기를 확인한다.
            long sizeBytes = attachment.getSizeBytes();
            if (sizeBytes < 1 || sizeBytes > MAX_IMAGE_SIZE_BYTES) {
                throw new AttachmentException(AttachmentErrorCode.ATTACHMENT_LIMIT_EXCEEDED);
            }
        }
    }
}
