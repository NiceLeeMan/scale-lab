package io.github.niceleeman.scalelab.auth.infra.jwt;

import java.time.Instant;

public record IssuedToken(String token, Instant expiresAt) {
}
