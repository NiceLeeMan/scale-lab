package io.github.niceleeman.scalelab.board.post.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PostUpdateRequest(
        @NotBlank @Size(max = 100) String title,
        @NotBlank @Size(max = 500) String content
) {
}
