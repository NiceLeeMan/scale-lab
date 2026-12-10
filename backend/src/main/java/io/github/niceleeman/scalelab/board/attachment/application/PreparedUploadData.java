package io.github.niceleeman.scalelab.board.attachment.application;

import java.time.OffsetDateTime;

//요청 업로드를 DB에 저장하는 것을 표현한 모델
public record PreparedUploadData(
        Long userId,
        String originalFilename,
        Long declaredSizeBytes,
        String declaredContentType,
        String storageKey,
        OffsetDateTime uploadExpiresAt,
        OffsetDateTime completeBefore
) {
}