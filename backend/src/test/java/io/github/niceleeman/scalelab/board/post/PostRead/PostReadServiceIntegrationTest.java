package io.github.niceleeman.scalelab.board.post.PostRead;

import io.github.niceleeman.scalelab.board.post.api.dto.PostListResponse;
import io.github.niceleeman.scalelab.board.post.application.PostReadService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@MockitoBean(types = {S3Client.class, S3Presigner.class})
@Transactional
public class PostReadServiceIntegrationTest {

    @Autowired
    private PostReadService postReadService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private OffsetDateTime baseCreatedAt;
    private long baseLikeCount;
    private long baseViewCount;

    @BeforeEach
    void setUp() {
        // 기존 게시글을 삭제하지 않고 테스트 게시글이 정렬 결과의 앞에 오도록 기준값을 구한다.
        baseCreatedAt = jdbcTemplate.queryForObject(
                "SELECT COALESCE(MAX(created_at), CURRENT_TIMESTAMP) FROM posts",
                (rs, rowNum) -> rs.getObject(1, OffsetDateTime.class)
        ).plusSeconds(1);
        baseLikeCount = jdbcTemplate.queryForObject(
                "SELECT COALESCE(MAX(like_count), 0) FROM posts", Long.class
        ) + 1;
        baseViewCount = jdbcTemplate.queryForObject(
                "SELECT COALESCE(MAX(view_count), 0) FROM posts", Long.class
        ) + 1;
    }

    @Test
    @DisplayName("최신순 조회 시 작성 시각과 게시글 ID를 내림차순으로 정렬한다")
    void retrievesPostsOrderedByCreatedAtAndPostId() {
        // given: 작성 시각이 다르거나 같은 게시글을 저장한다.
        long newerId = insertPost(baseCreatedAt.plusSeconds(1), 0, 0);
        long olderId = insertPost(baseCreatedAt, 0, 0);
        long sameTimeHigherId = insertPost(baseCreatedAt.plusSeconds(1), 0, 0);

        // when
        PostListResponse response = postReadService.getPostList(1, "LATEST");

        // then
        assertEquals(List.of(sameTimeHigherId, newerId, olderId), postIds(response).subList(0, 3));
    }

    @Test
    @DisplayName("추천순 조회 시 추천수, 작성 시각, 게시글 ID를 내림차순으로 정렬한다")
    void retrievesPostsOrderedByLikeCountCreatedAtAndPostId() {
        // given: 추천수가 다르거나 같고, 작성 시각까지 같은 게시글을 저장한다.
        long highNewerId = insertPost(baseCreatedAt.plusSeconds(1), baseLikeCount + 1, 0);
        long lowNewerId = insertPost(baseCreatedAt.plusSeconds(2), baseLikeCount, 0);
        long highOlderId = insertPost(baseCreatedAt, baseLikeCount + 1, 0);
        long sameTimeHigherId = insertPost(baseCreatedAt.plusSeconds(1), baseLikeCount + 1, 0);

        // when
        PostListResponse response = postReadService.getPostList(1, "LIKES");

        // then
        assertEquals(List.of(sameTimeHigherId, highNewerId, highOlderId, lowNewerId),
                postIds(response).subList(0, 4));
    }

    @Test
    @DisplayName("조회순 조회 시 조회수, 작성 시각, 게시글 ID를 내림차순으로 정렬한다")
    void retrievesPostsOrderedByViewCountCreatedAtAndPostId() {
        // given: 조회수가 다르거나 같고, 작성 시각까지 같은 게시글을 저장한다.
        long highNewerId = insertPost(baseCreatedAt.plusSeconds(1), 0, baseViewCount + 1);
        long lowNewerId = insertPost(baseCreatedAt.plusSeconds(2), 0, baseViewCount);
        long highOlderId = insertPost(baseCreatedAt, 0, baseViewCount + 1);
        long sameTimeHigherId = insertPost(baseCreatedAt.plusSeconds(1), 0, baseViewCount + 1);

        // when
        PostListResponse response = postReadService.getPostList(1, "VIEWS");

        // then
        assertEquals(List.of(sameTimeHigherId, highNewerId, highOlderId, lowNewerId),
                postIds(response).subList(0, 4));
    }

    @Test
    @DisplayName("최신순 2페이지 조회 시 처음 50개를 건너뛰고 다음 50개를 반환한다")
    void retrievesSecondPageUsingOffsetOfFifty() {
        // given: 작성 시각이 같은 게시글 301개를 저장한다.
        List<Long> insertedPostIds = new ArrayList<>();
        for (int i = 0; i < 301; i++) {
            insertedPostIds.add(insertPost(baseCreatedAt, 0, 0));
        }

        // when
        PostListResponse response = postReadService.getPostList(2, "LATEST");

        // then: ID 내림차순의 51~100번째 게시글과 2~6페이지 번호를 확인한다.
        List<Long> expectedPostIds = insertedPostIds.reversed().subList(50, 100);
        assertEquals(expectedPostIds, postIds(response));
        assertEquals(List.of(2, 3, 4, 5, 6), response.pageNumbers());
    }

    private long insertPost(OffsetDateTime createdAt, long likeCount, long viewCount) {
        // 정렬 조건을 정확히 설정하기 위해 테스트 데이터만 SQL로 직접 저장한다.
        return jdbcTemplate.queryForObject("""
                INSERT INTO posts (user_id, nickname, title, content, created_at, like_count, view_count, comment_count)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                RETURNING post_id
                """, Long.class, 1L, "테스트 작성자", "테스트 제목", "테스트 본문",
                createdAt, likeCount, viewCount, 0L);
    }

    private List<Long> postIds(PostListResponse response) {
        return response.items().stream()
                .map(item -> Long.valueOf(item.postId()))
                .toList();
    }
}
