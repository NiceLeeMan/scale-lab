package io.github.niceleeman.scalelab.board.comment.application;

import io.github.niceleeman.scalelab.board.post.infra.persist.entity.Post;
import io.github.niceleeman.scalelab.board.post.infra.persist.repository.PostContentRepository;
import io.github.niceleeman.scalelab.user.domain.UserStatus;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// 컨트롤러부터 DB까지 검증하는 테스트의 패키지 위치는 추후 조정할 수 있다.
@SpringBootTest(properties = {
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.hbm2ddl.create_namespaces=true"
})
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@MockitoBean(types = {S3Client.class, S3Presigner.class})
class CommentReadIntegrationTest {

    private static final String COMMENT_PATH = "/api/posts/{postId}/comments";
    private static final String TEST_SCHEMA = "comment_read_test_" + UUID.randomUUID().toString().replace("-", "");
    private static final String AUTHOR_NICKNAME = "댓글 작성자";
    private static final OffsetDateTime CREATED_AT = OffsetDateTime.parse("2026-12-27T01:15:30Z");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PostContentRepository postContentRepository;

    @DynamicPropertySource
    static void useIsolatedSchema(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.hikari.schema", () -> TEST_SCHEMA);
        registry.add("spring.jpa.properties.hibernate.default_schema", () -> TEST_SCHEMA);
    }

    @Test
    @DisplayName("비로그인 댓글 목록은 페이지 경계에서도 작성 시각과 ID 내림차순을 유지한다")
    void returnsOnlyPostCommentsInOrderAcrossPages() throws Exception {
        // given — 대상 글에 같은 시각의 댓글 21개와 더 오래된 댓글 1개를 넣고, 다른 글에도 댓글을 넣는다.
        long authorId = saveAuthor();
        long postId = savePost(authorId);
        long otherPostId = savePost(authorId);
        List<String> sameTimeCommentIds = new ArrayList<>();
        for (int index = 1; index <= 21; index++) {
            sameTimeCommentIds.add(saveComment(postId, authorId, "댓글 " + index, CREATED_AT));
        }
        String olderCommentId = saveComment(postId, authorId, "오래된 댓글", CREATED_AT.minusDays(1));
        saveComment(otherPostId, authorId, "다른 게시글의 댓글", CREATED_AT.plusDays(1));
        List<String> expectedFirstPageIds = sameTimeCommentIds.reversed().subList(0, 20);

        // when — 비로그인 상태에서 첫 페이지, 두 번째 페이지, 범위 밖 페이지를 요청한다.
        ResultActions firstPage = mvc.perform(get(COMMENT_PATH, postId));
        ResultActions secondPage = mvc.perform(get(COMMENT_PATH, postId).queryParam("page", "2"));
        ResultActions outsidePage = mvc.perform(get(COMMENT_PATH, postId).queryParam("page", "3"));

        // then — 대상 글의 댓글만 정해진 순서로 이어지고, 범위 밖 페이지는 빈 배열을 반환한다.
        firstPage.andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.pageNumbers", contains(1, 2)))
                .andExpect(jsonPath("$.items[*].commentId", contains(expectedFirstPageIds.toArray(String[]::new))))
                .andExpect(jsonPath("$.items[0].content").value("댓글 21"))
                .andExpect(jsonPath("$.items[0].authorNickname").value(AUTHOR_NICKNAME))
                .andExpect(jsonPath("$.items[0].createdAt").value(CREATED_AT.toString()));
        secondPage.andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(2))
                .andExpect(jsonPath("$.pageNumbers", contains(2)))
                .andExpect(jsonPath("$.items[*].commentId", contains(sameTimeCommentIds.getFirst(), olderCommentId)));
        outsidePage.andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(3))
                .andExpect(jsonPath("$.items").isArray())
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.pageNumbers").isArray())
                .andExpect(jsonPath("$.pageNumbers").isEmpty());
    }

    @Test
    @DisplayName("댓글이 없는 게시글은 첫 페이지에 빈 배열을 반환한다")
    void returnsEmptyArraysForPostWithoutComments() throws Exception {
        // given — 댓글을 작성하지 않은 게시글을 준비한다.
        long postId = savePost(saveAuthor());

        // when — 페이지 번호를 생략하고 댓글 목록을 요청한다.
        ResultActions result = mvc.perform(get(COMMENT_PATH, postId));

        // then — 200과 첫 페이지 번호, 두 빈 JSON 배열을 반환한다.
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.items").isArray())
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.pageNumbers").isArray())
                .andExpect(jsonPath("$.pageNumbers").isEmpty());
    }

    @Test
    @DisplayName("존재하지 않는 게시글의 댓글 목록은 404로 응답한다")
    void returnsNotFoundForMissingPost() throws Exception {
        // given — 격리된 테스트 스키마에 존재하지 않는 게시글 ID를 사용한다.
        long missingPostId = Long.MAX_VALUE;

        // when — 해당 게시글의 댓글 목록을 요청한다.
        ResultActions result = mvc.perform(get(COMMENT_PATH, missingPostId));

        // then — 실제 DB에서 게시글을 찾지 못해 404 POST_NOT_FOUND를 반환한다.
        result.andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("POST_NOT_FOUND"));
    }

    private long saveAuthor() {
        return jdbcTemplate.queryForObject("""
                INSERT INTO users (nickname, status, created_at)
                VALUES (?, ?, CURRENT_TIMESTAMP)
                RETURNING user_id
                """, Long.class, AUTHOR_NICKNAME + " " + UUID.randomUUID(), UserStatus.ACTIVE.name());
    }

    private long savePost(long authorId) {
        return postContentRepository.save(new Post(authorId, AUTHOR_NICKNAME, "제목", "본문")).getPostId();
    }

    private String saveComment(long postId, long authorId, String content, OffsetDateTime createdAt) {
        Long commentId = jdbcTemplate.queryForObject("""
                INSERT INTO comments (post_id, user_id, nickname, content, created_at)
                VALUES (?, ?, ?, ?, ?)
                RETURNING comment_id
                """, Long.class, postId, authorId, AUTHOR_NICKNAME, content, createdAt);
        return commentId.toString();
    }
}
