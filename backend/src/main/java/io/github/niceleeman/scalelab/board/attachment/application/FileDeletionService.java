package io.github.niceleeman.scalelab.board.attachment.application;

import io.github.niceleeman.scalelab.board.attachment.infra.storage.ObjectDeletionResult;
import io.github.niceleeman.scalelab.board.attachment.infra.storage.S3StorageClient;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class FileDeletionService {

    private static final int CHUNK_SIZE = 1_000;

    private final FileDeletionTaskWriter fileDeletionTaskWriter;
    private final S3StorageClient s3StorageClient;

    public FileDeletionService(FileDeletionTaskWriter fileDeletionTaskWriter, S3StorageClient s3StorageClient) {
        this.fileDeletionTaskWriter = fileDeletionTaskWriter;
        this.s3StorageClient = s3StorageClient;
    }

    public void deletePendingFiles() {
        List<FileDeletionTarget> targets = fileDeletionTaskWriter.prepareTasks(CHUNK_SIZE);
        if (targets.isEmpty()) {
            return;
        }

        List<String> storageKeys = targets.stream().map(FileDeletionTarget::storageKey).toList();
        ObjectDeletionResult result = s3StorageClient.deleteObjects(storageKeys);
        fileDeletionTaskWriter.saveResults(targets, result);
    }
}
