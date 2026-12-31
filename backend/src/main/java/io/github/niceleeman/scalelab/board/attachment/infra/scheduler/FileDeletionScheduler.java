package io.github.niceleeman.scalelab.board.attachment.infra.scheduler;

import io.github.niceleeman.scalelab.board.attachment.application.FileDeletionService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

@Component
public class FileDeletionScheduler {

    private final FileDeletionService fileDeletionService;

    public FileDeletionScheduler(FileDeletionService fileDeletionService) {
        this.fileDeletionService = fileDeletionService;
    }

    @Scheduled(initialDelay = 12, fixedDelay = 12, timeUnit = TimeUnit.HOURS)
    public void deletePendingFiles() {
        fileDeletionService.deletePendingFiles();
    }
}
