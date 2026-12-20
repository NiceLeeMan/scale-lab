package io.github.niceleeman.scalelab.board.post.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;

public record PostCreateRequest(

        @NotBlank
        @Size(max = 100)
        String title,

        @NotBlank
        @Size(max = 500)
        String content,

        @NotNull
        @Size(max = 15)
        List<@NotNull @Positive Long> fileIds

) {
}