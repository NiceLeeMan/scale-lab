package io.github.niceleeman.scalelab.board.post.infra.persist.repository;


import io.github.niceleeman.scalelab.board.post.infra.persist.entity.PostLike;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface PostReadRepository extends JpaRepository<PostLike, Long> {
}
