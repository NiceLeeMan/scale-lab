package io.github.niceleeman.scalelab.board.post.PostContent;

import io.github.niceleeman.scalelab.board.attachment.domain.FileDeletionReason;
import io.github.niceleeman.scalelab.board.attachment.domain.FileType;
import io.github.niceleeman.scalelab.board.attachment.infra.persist.entity.Attachment;
import io.github.niceleeman.scalelab.board.attachment.infra.persist.repository.AttachmentRepository;
import io.github.niceleeman.scalelab.board.post.application.PostContentService;
import io.github.niceleeman.scalelab.board.post.infra.persist.entity.Post;
import io.github.niceleeman.scalelab.board.post.infra.persist.repository.PostContentRepository;
import io.github.niceleeman.scalelab.board.post.infra.persist.repository.PostLikeRepository;
import org.junit.jupiter.api.BeforeAll;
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

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.hbm2ddl.create_namespaces=true"
})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@MockitoBean(types = {S3Client.class, S3Presigner.class})
class PostDeleteServiceIntegrationTest {

    private static final long AUTHOR_ID = 1L;
    private static final String TEST_SCHEMA = "post_delete_test_" + UUID.randomUUID().toString().replace("-", "");

    @Autowired
    private PostContentService postContentService;

    @Autowired
    private PostContentRepository postContentRepository;

    @Autowired
    private AttachmentRepository attachmentRepository;

    @Autowired
    private PostLikeRepository postLikeRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @DynamicPropertySource
    static void useIsolatedSchema(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.hikari.schema", () -> TEST_SCHEMA);
        registry.add("spring.jpa.properties.hibernate.default_schema", () -> TEST_SCHEMA);
    }

    @BeforeAll
    static void applyPostDeleteMigration(@Autowired JdbcTemplate jdbcTemplate) throws IOException {
        String migration = Files.readString(Path.of("db", "migrations", "0026_post_delete_cascade.sql"));
        // 실제 마이그레이션을 현재 테스트에 할당된 스키마에 적용한다.
        jdbcTemplate.execute(migration.replace("public.", TEST_SCHEMA + "."));
    }

    @Test
    @DisplayName("첨부와 추천이 있는 글을 삭제하면 연결된 행이 지워지고 원본 정리 작업이 남는다")
    void deletesPostWithAttachmentsAndLikes() {
        Long postId = savePost();
        long likerId = 2L;
        String firstKey = "uploads/first.png";
        String secondKey = "uploads/second.png";
        Long firstFileId = saveAttachment(postId, 1L, "first.png", firstKey);
        Long secondFileId = saveAttachment(postId, 2L, "second.png", secondKey);
        jdbcTemplate.update("INSERT INTO post_likes (post_id, user_id) VALUES (?, ?)", postId, likerId);

        Long deletedPostId = postContentService.deletePost(postId, AUTHOR_ID);

        assertEquals(postId, deletedPostId);
        assertFalse(postContentRepository.existsById(postId));
        assertTrue(attachmentRepository.findAllById(List.of(firstFileId, secondFileId)).isEmpty());
        assertFalse(postLikeRepository.existsByPostIdAndUserId(postId, likerId));
        assertEquals(List.of(firstKey, secondKey), jdbcTemplate.queryForList("""
                SELECT storage_key
                FROM file_deletion_tasks
                WHERE reason = ? AND storage_key IN (?, ?)
                ORDER BY storage_key
                """, String.class, FileDeletionReason.POST_DELETED.name(), firstKey, secondKey));
    }

    @Test
    @DisplayName("첨부가 없는 글을 삭제하면 게시글이 지워지고 정리 작업은 늘어나지 않는다")
    void deletesPostWithoutAttachments() {
        Long postId = savePost();
        Long taskCountBefore = jdbcTemplate.queryForObject("SELECT count(*) FROM file_deletion_tasks", Long.class);

        Long deletedPostId = postContentService.deletePost(postId, AUTHOR_ID);

        assertEquals(postId, deletedPostId);
        assertFalse(postContentRepository.existsById(postId));
        assertEquals(taskCountBefore, jdbcTemplate.queryForObject("SELECT count(*) FROM file_deletion_tasks", Long.class));
    }

    private Long savePost() {
        return postContentRepository.save(new Post(AUTHOR_ID, "테스트 작성자", "테스트 제목", "테스트 본문")).getPostId();
    }

    private Long saveAttachment(Long postId, Long uploadRequestId, String filename, String storageKey) {
        Attachment attachment = new Attachment(
                uploadRequestId, AUTHOR_ID, filename, storageKey, FileType.IMAGE, "image/png", 1_024L
        );
        attachment.attachToPost(postId);
        return attachmentRepository.save(attachment).getFileId();
    }

    // TODO: MockMvc로 삭제 성공 응답의 문자열 postId와 400, 401, 403, 404 응답 계약을 검증한다.
    // TODO: 기존 저장 키 작업의 상태·사유 보존과 삭제 재요청 시 중복 등록 방지를 검증한다.
    // TODO: 작업 등록 실패와 게시글 삭제 실패 시 각각 전체 트랜잭션 롤백을 검증한다.
    // TODO: 삭제 커밋 후 새 목록·상세 조회에 삭제가 반영되는지 검증한다.
    // TODO: 댓글 테이블이 도입되면 게시글 삭제 시 댓글 연쇄 삭제를 검증한다.
}
