package io.github.niceleeman.scalelab.board.attachment.domain;

public enum FileDeletionReason {
    POST_DELETED,
    ATTACHMENT_REMOVED,
    UNLINKED_FILE_EXPIRED,
    INCOMPLETE_UPLOAD_EXPIRED,
    VALIDATION_FAILED,
    USER_WITHDRAWN
}