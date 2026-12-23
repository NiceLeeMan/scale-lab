package io.github.niceleeman.scalelab.board.attachment.infra.persist.repository;

import io.github.niceleeman.scalelab.board.attachment.infra.persist.entity.Attachment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AttachmentRepository extends JpaRepository<Attachment, Long> {
    List<Attachment> findAllByPostId(Long postId);
}
