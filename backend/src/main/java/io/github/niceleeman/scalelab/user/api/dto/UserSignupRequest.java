package io.github.niceleeman.scalelab.user.api.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UserSignupRequest(
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(min = 15, max = 64) @Pattern(regexp = "[A-Za-z0-9]+") String password,
        @NotBlank String nickname
) {
}
