package io.github.niceleeman.scalelab.board.attachment.infra.storage;

import java.util.Map;
import java.util.Set;

public record ObjectDeletionResult(Set<String> deletedKeys, Map<String, String> failedKeys) {

    public ObjectDeletionResult {
        deletedKeys = Set.copyOf(deletedKeys);
        failedKeys = Map.copyOf(failedKeys);
    }
}
