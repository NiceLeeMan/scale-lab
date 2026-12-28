package io.github.niceleeman.scalelab.auth.domain;

import java.time.Duration;

public enum TokenType {
    ACCESS("access", Duration.ofMinutes(15)),
    REFRESH("refresh", Duration.ofDays(14));

    private final String claimValue;
    private final Duration lifetime;

    TokenType(String claimValue, Duration lifetime) {
        this.claimValue = claimValue;
        this.lifetime = lifetime;
    }

    public String claimValue() {
        return claimValue;
    }

    public Duration lifetime() {
        return lifetime;
    }
}
