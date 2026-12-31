package io.github.niceleeman.scalelab.auth.infra.persist.repository;

import io.github.niceleeman.scalelab.auth.infra.persist.entity.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    @Modifying
    @Query("""
            UPDATE RefreshToken r SET r.user = NULL, r.token = NULL
            WHERE r.token = :token AND r.user.userId = :userId
            """)
    void revokeByTokenAndUserId(@Param("token") String token, @Param("userId") Long userId);
}
