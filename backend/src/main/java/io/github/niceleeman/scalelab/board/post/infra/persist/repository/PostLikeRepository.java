package io.github.niceleeman.scalelab.board.post.infra.persist.repository;

import io.github.niceleeman.scalelab.board.post.infra.persist.entity.PostLike;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface PostLikeRepository extends JpaRepository<PostLike,Long> {
    boolean existsByPostIdAndUserId(Long postId, Long userId);

    @Modifying
    @Query("UPDATE PostLike pl SET pl.userId = NULL WHERE pl.userId = :userId")
    void detachUser(@Param("userId") Long userId);
}
