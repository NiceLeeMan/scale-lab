package io.github.niceleeman.scalelab.board.comment.infra.persist.repository;

import io.github.niceleeman.scalelab.board.comment.infra.persist.entity.Comment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CommentRepository extends JpaRepository<Comment, Long> {

    Optional<Comment> findByCommentIdAndPost_PostId(Long commentId, Long postId);

    @Modifying
    @Query("UPDATE Comment c SET c.author = NULL WHERE c.author.userId = :userId")
    void detachUser(@Param("userId") Long userId);

    /**
     * 게시글 목록 조회와 동일하게 지정된 오프셋만큼 건너뛰고 지정된 한도까지 조회한다.
     * 게시글 목록은 JPQL에 {@code Pageable}로 조회 범위를 적용하고,
     * 댓글 목록은 네이티브 SQL의 {@code LIMIT}과 {@code OFFSET}에 값을 직접 전달한다.
     * 차이는 없으며 구현만 다르게 표해봤다
     *
     */
    @Query(value = """
            SELECT c.*
            FROM comments c
            WHERE c.post_id = :postId
            ORDER BY c.created_at DESC, c.comment_id DESC
            LIMIT :limit OFFSET :offset
            """, nativeQuery = true)
    List<Comment> findCommentsByPostId(
            @Param("postId") Long postId,
            @Param("offset") long offset,
            @Param("limit") int limit
    );
}
