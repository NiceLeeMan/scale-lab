package io.github.niceleeman.scalelab.board.post.application.validator;



import io.github.niceleeman.scalelab.board.attachment.infra.persist.entity.Attachment;
import io.github.niceleeman.scalelab.board.attachment.infra.persist.repository.AttachmentRepository;

import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class PostContentValidator {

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
}
