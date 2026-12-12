package io.github.niceleeman.scalelab.board.attachment.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record UploadPrepareRequest(
        @NotBlank String originalFilename,
        @NotNull @Positive Integer sizeBytes,
        @NotBlank String contentType

) {
}
