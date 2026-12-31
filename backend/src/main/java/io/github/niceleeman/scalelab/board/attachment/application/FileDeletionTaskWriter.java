package io.github.niceleeman.scalelab.board.attachment.application;

import io.github.niceleeman.scalelab.board.attachment.domain.FileDeletionTaskStatus;
import io.github.niceleeman.scalelab.board.attachment.infra.persist.entity.FileDeletionTask;
import io.github.niceleeman.scalelab.board.attachment.infra.persist.repository.FileDeletionTaskRepository;
import io.github.niceleeman.scalelab.board.attachment.infra.storage.ObjectDeletionResult;
import jakarta.transaction.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.util.List;

@Service
public class FileDeletionTaskWriter {

    private static final Logger log = LoggerFactory.getLogger(FileDeletionTaskWriter.class);
    private static final String UNKNOWN_RESULT = "UNKNOWN_RESULT: S3 삭제 결과를 확인하지 못했습니다.";

    private final FileDeletionTaskRepository fileDeletionTaskRepository;

    public FileDeletionTaskWriter(FileDeletionTaskRepository fileDeletionTaskRepository) {
        this.fileDeletionTaskRepository = fileDeletionTaskRepository;
    }

    @Transactional
    public List<FileDeletionTarget> prepareTasks(int limit) {
        OffsetDateTime now = OffsetDateTime.now();
        List<FileDeletionTask> tasks = fileDeletionTaskRepository.findTasksReadyForDeletion(
                FileDeletionTaskStatus.PENDING,
                now,
                PageRequest.of(0, limit)
        );

        for (FileDeletionTask task : tasks) {
            task.markProcessing(now);
        }

        return tasks.stream()
                .map(task -> new FileDeletionTarget(task.getTaskId(), task.getStorageKey()))
                .toList();
    }

    @Transactional
    public void saveResults(List<FileDeletionTarget> targets, ObjectDeletionResult result) {
        List<Long> taskIds = targets.stream().map(FileDeletionTarget::taskId).toList();
        List<FileDeletionTask> tasks = fileDeletionTaskRepository.findAllById(taskIds);
        OffsetDateTime now = OffsetDateTime.now();

        for (FileDeletionTask task : tasks) {
            String storageKey = task.getStorageKey();
            String error = result.failedKeys().get(storageKey);
            if (error == null && result.deletedKeys().contains(storageKey)) {
                task.markCompleted(now);
            } else {
                String lastError = error == null ? UNKNOWN_RESULT : error;
                task.markFailed(lastError);
                log.warn("파일 삭제 작업 실패: taskId={}, storageKey={}, error={}",
                        task.getTaskId(), storageKey, lastError);
            }
        }
    }
}
