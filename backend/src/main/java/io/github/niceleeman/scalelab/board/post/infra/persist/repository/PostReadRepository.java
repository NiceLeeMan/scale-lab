package io.github.niceleeman.scalelab.board.post.infra.persist.repository;


import io.github.niceleeman.scalelab.board.post.infra.persist.entity.Post;
import io.github.niceleeman.scalelab.board.post.infra.persist.projection.PostListProjection;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

// 예전에 커밋했었던거를 추후 PR에 기록해놔야할듯.
@Repository
public interface PostReadRepository extends JpaRepository<Post, Long> {

    @Query("""
            SELECT p.postId, p.title, p.nickname, p.createdAt,
                   p.viewCount, p.likeCount, p.commentCount
            FROM Post p
            """)
    List<PostListProjection> getPostList(Pageable pageable);

}
