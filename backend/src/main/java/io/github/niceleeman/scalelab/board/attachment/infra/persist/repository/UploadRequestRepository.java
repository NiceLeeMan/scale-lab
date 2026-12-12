package io.github.niceleeman.scalelab.board.attachment.infra.persist.repository;

import io.github.niceleeman.scalelab.board.attachment.infra.persist.entity.UploadRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;


@Repository
public interface UploadRequestRepository extends JpaRepository<UploadRequest,Long> {
}
