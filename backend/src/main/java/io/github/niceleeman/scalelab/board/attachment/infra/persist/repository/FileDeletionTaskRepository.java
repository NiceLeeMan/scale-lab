package io.github.niceleeman.scalelab.board.attachment.infra.persist.repository;

import io.github.niceleeman.scalelab.board.attachment.domain.FileDeletionTaskStatus;
import io.github.niceleeman.scalelab.board.attachment.infra.persist.entity.FileDeletionTask;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.OffsetDateTime;
import java.util.List;

@Repository
public interface FileDeletionTaskRepository extends JpaRepository<FileDeletionTask,Long> {
    @Query("""
            SELECT task
            FROM FileDeletionTask task
            WHERE task.status = :status
              AND task.nextAttemptAt <= :now
            ORDER BY task.requestedAt ASC, task.taskId ASC
            """)
    List<FileDeletionTask> findTasksReadyForDeletion(
            @Param("status") FileDeletionTaskStatus status,
            @Param("now") OffsetDateTime now,
            Pageable pageable
    );

    @Modifying
    @Query(value = """
            INSERT INTO file_deletion_tasks (storage_key, reason)
            SELECT f.storage_key, :reason
            FROM files f
            WHERE f.post_id = :postId
            ON CONFLICT (storage_key) DO NOTHING
            """, nativeQuery = true)
    void insertDeletionTasksForPostAttachments(@Param("postId") Long postId, @Param("reason") String reason);

    @Modifying
    @Query(value = """
            INSERT INTO file_deletion_tasks (storage_key, reason)
            SELECT f.storage_key, :reason
            FROM files f
            WHERE f.post_id = :postId AND f.file_id IN (:fileIds)
            ON CONFLICT (storage_key) DO NOTHING
            """, nativeQuery = true)
    void insertDeletionTasksForAttachments(@Param("postId") Long postId,
                                          @Param("fileIds") List<Long> fileIds,
                                          @Param("reason") String reason);

    boolean existsByStorageKeyIn(List<String> storageKeys);
}
