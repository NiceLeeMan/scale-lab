package io.github.niceleeman.scalelab.board.attachment.infra.persist.repository;

import io.github.niceleeman.scalelab.board.attachment.infra.persist.entity.FileDeletionTask;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface FileDeletionTaskRepository extends JpaRepository<FileDeletionTask,Long> {
    @Modifying
    @Query(value = """
            INSERT INTO file_deletion_tasks (storage_key, reason)
            SELECT f.storage_key, :reason
            FROM files f
            WHERE f.post_id = :postId
            ON CONFLICT (storage_key) DO NOTHING
            """, nativeQuery = true)
    void insertDeletionTasksForPostAttachments(@Param("postId") Long postId, @Param("reason") String reason);
}
