package io.github.niceleeman.scalelab.auth.infra.persist.repository;

import io.github.niceleeman.scalelab.auth.infra.persist.entity.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {
}
