package io.github.niceleeman.scalelab.user.infra.persist.repository;

import io.github.niceleeman.scalelab.user.infra.persist.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {

    boolean existsByEmail(String email);

    boolean existsByNickname(String nickname);
}
