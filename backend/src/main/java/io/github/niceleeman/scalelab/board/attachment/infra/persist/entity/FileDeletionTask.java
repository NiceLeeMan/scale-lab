package io.github.niceleeman.scalelab.board.attachment.infra.persist.entity;

import io.github.niceleeman.scalelab.board.attachment.domain.FileDeletionReason;
import io.github.niceleeman.scalelab.board.attachment.domain.FileDeletionTaskStatus;
import jakarta.persistence.*;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import java.time.OffsetDateTime;

@Entity
@Table(name = "file_deletion_tasks")
@Getter
public class FileDeletionTask {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "task_id")
    private Long taskId;

    @NotNull
    @Column(
            name = "storage_key",
            nullable = false,
            unique = true,
            columnDefinition = "TEXT"
    )
    private String storageKey;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "reason", nullable = false, length = 30)
    private FileDeletionReason reason;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    @ColumnDefault("'PENDING'")
    private FileDeletionTaskStatus status = FileDeletionTaskStatus.PENDING;

    @Min(0)
    @Max(4)
    @Column(name = "attempt_count", nullable = false)
    @ColumnDefault("0")
    private int attemptCount = 0;

    @Generated(event = EventType.INSERT)
    @ColumnDefault("CURRENT_TIMESTAMP")
    @Column(
            name = "requested_at",
            nullable = false,
            insertable = false,
            updatable = false,
            columnDefinition = "TIMESTAMPTZ"
    )
    private OffsetDateTime requestedAt;

    @Generated(event = EventType.INSERT)
    @ColumnDefault("CURRENT_TIMESTAMP")
    @Column(
            name = "next_attempt_at",
            nullable = false,
            insertable = false,
            columnDefinition = "TIMESTAMPTZ"
    )
    private OffsetDateTime nextAttemptAt;

    @Column(
            name = "processing_started_at",
            columnDefinition = "TIMESTAMPTZ"
    )
    private OffsetDateTime processingStartedAt;

    @Column(
            name = "completed_at",
            columnDefinition = "TIMESTAMPTZ"
    )
    private OffsetDateTime completedAt;

    @Column(name = "last_error", columnDefinition = "TEXT")
    private String lastError;

    protected FileDeletionTask() {
    }

    public FileDeletionTask(
            String storageKey,
            FileDeletionReason reason
    ) {
        this.storageKey = storageKey;
        this.reason = reason;
    }

    public void markProcessing(OffsetDateTime startedAt) {
        if (status != FileDeletionTaskStatus.PENDING) {
            throw new IllegalStateException("대기 중인 삭제 작업만 처리할 수 있습니다.");
        }

        status = FileDeletionTaskStatus.PROCESSING;
        attemptCount++;
        processingStartedAt = startedAt;
        completedAt = null;
        lastError = null;
    }

    public void markCompleted(OffsetDateTime completedAt) {
        requireProcessing();
        status = FileDeletionTaskStatus.COMPLETED;
        this.completedAt = completedAt;
        lastError = null;
    }

    public void markFailed(String lastError) {
        requireProcessing();
        status = FileDeletionTaskStatus.FAILED;
        this.lastError = lastError;
    }

    private void requireProcessing() {
        if (status != FileDeletionTaskStatus.PROCESSING) {
            throw new IllegalStateException("처리 중인 삭제 작업만 결과를 기록할 수 있습니다.");
        }
    }
}
