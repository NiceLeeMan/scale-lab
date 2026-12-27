package io.github.niceleeman.scalelab.board.comment.api.dto;

import jakarta.validation.constraints.NotBlank;
import org.hibernate.validator.constraints.CodePointLength;

import java.util.regex.Pattern;

public record CommentCreateRequest(
        @NotBlank
        @CodePointLength(max = 500)
        String content
) {
    private static final Pattern SURROUNDING_WHITESPACE =
            Pattern.compile("\\A\\s+|\\s+\\z", Pattern.UNICODE_CHARACTER_CLASS);

    public CommentCreateRequest {
        if (content != null) {
            content = SURROUNDING_WHITESPACE.matcher(content).replaceAll("");
        }
    }
}
