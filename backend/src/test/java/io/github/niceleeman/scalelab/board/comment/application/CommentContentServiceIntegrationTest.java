package io.github.niceleeman.scalelab.board.comment.application;

import io.github.niceleeman.scalelab.board.comment.api.dto.CommentCreateRequest;
import io.github.niceleeman.scalelab.board.comment.api.dto.CommentCreateResponse;
import io.github.niceleeman.scalelab.board.post.infra.persist.entity.Post;
import io.github.niceleeman.scalelab.board.post.infra.persist.repository.PostContentRepository;
import io.github.niceleeman.scalelab.user.domain.UserStatus;
import io.github.niceleeman.scalelab.user.infra.persist.entity.User;
import io.github.niceleeman.scalelab.user.infra.persist.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.time.OffsetDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.hbm2ddl.create_namespaces=true"
})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@MockitoBean(types = {S3Client.class, S3Presigner.class})
class CommentContentServiceIntegrationTest {

    private static final String TEST_SCHEMA = "comment_create_test_" + UUID.randomUUID().toString().replace("-", "");

    @Autowired
    private CommentContentService commentContentService;

    @Autowired
    private PostContentRepository postContentRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @DynamicPropertySource
    static void useIsolatedSchema(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.hikari.schema", () -> TEST_SCHEMA);
        registry.add("spring.jpa.properties.hibernate.default_schema", () -> TEST_SCHEMA);
    }

    @Test
    @DisplayName("댓글을 커밋하고 작성 당시 닉네임과 DB 생성 시각을 저장한다")
    void persistsCommentWithOriginalNicknameAndCreationTime() {
        String originalNickname = "작성 당시 닉네임";
        Long authorId = jdbcTemplate.queryForObject("""
                INSERT INTO users (nickname, status, created_at)
                VALUES (?, ?, CURRENT_TIMESTAMP)
                RETURNING user_id
                """, Long.class, originalNickname, UserStatus.ACTIVE.name());
        User author = userRepository.findById(authorId).orElseThrow();
        Post post = postContentRepository.save(new Post(authorId, originalNickname, "제목", "게시글 본문"));
        String content = "첫 줄\n두 번째 줄 🙂";

        CommentCreateResponse response = commentContentService.createComment(
                post.getPostId(), author, new CommentCreateRequest(" \t" + content + "\r\n")
        );

        assertEquals(1, jdbcTemplate.update(
                "UPDATE users SET nickname = ? WHERE user_id = ?", "변경된 닉네임", authorId));

        CommentCreateResponse stored = jdbcTemplate.queryForObject("""
                SELECT comment_id, post_id, user_id, content, nickname, created_at
                FROM comments
                WHERE comment_id = ?
                """, (rs, rowNum) -> new CommentCreateResponse(
                rs.getString("comment_id"),
                rs.getString("post_id"),
                rs.getString("user_id"),
                rs.getString("content"),
                rs.getString("nickname"),
                rs.getObject("created_at", OffsetDateTime.class)
        ), Long.valueOf(response.commentId()));

        assertNotNull(stored);
        assertEquals(post.getPostId().toString(), stored.postId());
        assertEquals(authorId.toString(), stored.authorId());
        assertEquals(content, stored.content());
        assertEquals(originalNickname, stored.authorNickname());
        assertNotNull(stored.createdAt());
        assertNotNull(response.createdAt());
        assertEquals(stored.createdAt().toInstant(), response.createdAt().toInstant());
    }
}
