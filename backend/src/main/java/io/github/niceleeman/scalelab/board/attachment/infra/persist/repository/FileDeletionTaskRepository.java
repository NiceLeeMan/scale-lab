package io.github.niceleeman.scalelab.board.attachment.infra.persist.repository;

import io.github.niceleeman.scalelab.board.attachment.infra.persist.entity.FileDeletionTask;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface FileDeletionTaskRepository extends JpaRepository<FileDeletionTask,Long> {
}
