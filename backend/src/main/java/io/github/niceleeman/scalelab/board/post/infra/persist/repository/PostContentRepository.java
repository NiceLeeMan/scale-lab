package io.github.niceleeman.scalelab.board.post.infra.persist.repository;

import io.github.niceleeman.scalelab.board.post.infra.persist.entity.Post;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;


@Repository
public interface PostContentRepository extends JpaRepository<Post,Long> {

    @Modifying
    @Query("UPDATE Post p SET p.userId = NULL WHERE p.userId = :userId")
    void detachUser(@Param("userId") Long userId);

    @Modifying
    @Query("""
            UPDATE Post p
            SET p.title = :title, p.content = :content
            WHERE p.postId = :postId AND p.userId = :userId
            """)
    int updateContent(@Param("postId") Long postId,
                      @Param("userId") Long userId,
                      @Param("title") String title,
                      @Param("content") String content);

    @Modifying
    @Query("UPDATE Post p SET p.viewCount = p.viewCount + 1 WHERE p.postId = :postId")
    void incrementViewCount(@Param("postId") Long postId);
}
