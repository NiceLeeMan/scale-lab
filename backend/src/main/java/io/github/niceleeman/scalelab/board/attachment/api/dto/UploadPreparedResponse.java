package io.github.niceleeman.scalelab.board.attachment.api.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.OffsetDateTime;
import java.util.Map;

public record UploadPreparedResponse(
        String uploadRequestId,
        String uploadUrl,
        String method,
        Map<String, String> headers,

        @JsonFormat(
                pattern = "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
                timezone = "Asia/Seoul"
        )
        OffsetDateTime expiresAt,

        @JsonFormat(
                pattern = "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
                timezone = "Asia/Seoul"
        )
        OffsetDateTime completeBefore
) {
}