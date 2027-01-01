package io.github.niceleeman.scalelab.board.post.PostRead;

import io.github.niceleeman.scalelab.board.attachment.domain.FileType;
import io.github.niceleeman.scalelab.board.attachment.infra.persist.entity.Attachment;
import io.github.niceleeman.scalelab.board.attachment.infra.persist.repository.AttachmentRepository;
import io.github.niceleeman.scalelab.board.attachment.infra.storage.S3StorageClient;
import io.github.niceleeman.scalelab.board.post.api.controller.PostReadController;
import io.github.niceleeman.scalelab.board.post.api.dto.PostCreateRequest;
import io.github.niceleeman.scalelab.board.post.application.PostContentService;
import io.github.niceleeman.scalelab.global.exception.GlobalExceptionHandler;
import io.github.niceleeman.scalelab.user.infra.persist.entity.User;
import io.github.niceleeman.scalelab.user.infra.persist.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@MockitoBean(types = {S3Client.class, S3Presigner.class})
public class PostReadDetailsIntegrationTest {

    private static final String TITLE = "테스트 제목";
    private static final String CONTENT = "테스트 본문";

    @Autowired
    private PostReadController postReadController;

    @Autowired
    private PostContentService postContentService;

    @Autowired
    private AttachmentRepository attachmentRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @MockitoBean
    private S3StorageClient s3StorageClient;

    private final List<Long> createdPostIds = new ArrayList<>();
    private final List<Long> createdFileIds = new ArrayList<>();
    private User author;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        author = userRepository.save(new User("작성자-" + UUID.randomUUID()));
        mvc = MockMvcBuilders.standaloneSetup(postReadController)
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    @AfterEach
    void cleanUp() {
        attachmentRepository.deleteAllById(createdFileIds);
        for (Long postId : createdPostIds) {
            jdbcTemplate.update("DELETE FROM post_likes WHERE post_id = ?", postId);
            jdbcTemplate.update("DELETE FROM posts WHERE post_id = ?", postId);
        }
        userRepository.delete(author);
    }

    @Test
    @DisplayName("비로그인 상세조회는 빈 첨부 목록을 반환하고 요청마다 조회수를 올린다")
    void incrementsViewCountForEachAnonymousRequest() throws Exception {
        // given: 조회수가 8이고 첨부파일이 없는 게시글을 준비한다.
        long postId = createPost(List.of());
        jdbcTemplate.update("UPDATE posts SET view_count = ? WHERE post_id = ?", 8L, postId);

        // when & then: 첫 요청에는 집계 전 조회수가 담긴다.
        mvc.perform(get("/api/posts/{postId}", postId))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.postId").value(Long.toString(postId)))
                .andExpect(jsonPath("$.content").value(CONTENT))
                .andExpect(jsonPath("$.viewCount").value(8))
                .andExpect(jsonPath("$.likedByMe").value(false))
                .andExpect(jsonPath("$.attachments").isArray())
                .andExpect(jsonPath("$.attachments").isEmpty());

        // when & then: 두 번째 요청에는 첫 번째 증가분이 반영된다.
        mvc.perform(get("/api/posts/{postId}", postId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.viewCount").value(9));

        // then: 두 번째 증가분까지 DB에 커밋된다.
        Long storedViewCount = jdbcTemplate.queryForObject(
                "SELECT view_count FROM posts WHERE post_id = ?", Long.class, postId
        );
        assertEquals(10L, storedViewCount);
    }

    @Test
    @DisplayName("삭제된 게시글을 상세조회하면 404를 반환한다")
    void returnsNotFoundAfterPostDeletion() throws Exception {
        // given: 생성한 게시글을 DB에서 삭제한다.
        long postId = createPost(List.of());
        jdbcTemplate.update("DELETE FROM posts WHERE post_id = ?", postId);

        // when & then
        mvc.perform(get("/api/posts/{postId}", postId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("POST_NOT_FOUND"));
    }

    @Test
    @DisplayName("생성한 게시글의 상세 응답에 연결된 첨부파일의 정보와 접근 URL을 담는다")
    void returnsOnlyAttachmentsLinkedToTheCreatedPost() throws Exception {
        // given: 서로 다른 게시글에 첨부파일을 하나씩 연결한다.
        Attachment attachment = saveImage("photo.png", 1_024L);
        Attachment otherAttachment = saveImage("other.png", 2_048L);
        long postId = createPost(List.of(attachment.getFileId()));
        createPost(List.of(otherAttachment.getFileId()));
        String accessUrl = "https://example.com/photo.png";
        given(s3StorageClient.createAttachmentAccessUrl(attachment.getStorageKey())).willReturn(accessUrl);

        // when
        ResultActions response = mvc.perform(get("/api/posts/{postId}", postId));

        // then: 게시글 정보와 해당 게시글에 연결된 첨부파일만 반환한다.
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.postId").value(Long.toString(postId)))
                .andExpect(jsonPath("$.authorId").value(is(author.getUserId()), Long.class))
                .andExpect(jsonPath("$.authorNickname").value(author.getNickname()))
                .andExpect(jsonPath("$.title").value(TITLE))
                .andExpect(jsonPath("$.content").value(CONTENT))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.likeCount").value(0))
                .andExpect(jsonPath("$.commentCount").value(0));
        expectSingleAttachment(response, attachment, accessUrl);
    }

    @Test
    @DisplayName("추천 여부는 요청 사용자와 게시글에 따라 달라지고 추천 취소가 반영된다")
    void returnsCurrentLikeStatusForTheRequestingUser() throws Exception {
        // given: 각 사용자가 서로 다른 게시글에 추천을 누른 상태를 준비한다.
        long anotherUserId = author.getUserId() + 1;
        long postId = createPost(List.of());
        long anotherPostId = createPost(List.of());
        jdbcTemplate.update("INSERT INTO post_likes (post_id, user_id) VALUES (?, ?)", postId, author.getUserId());
        jdbcTemplate.update("INSERT INTO post_likes (post_id, user_id) VALUES (?, ?)", anotherPostId, anotherUserId);

        // when & then: 같은 글의 추천 여부는 요청한 사용자를 기준으로 판단한다.
        mvc.perform(get("/api/posts/{postId}", postId).principal(() -> author.getUserId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.likedByMe").value(true));
        mvc.perform(get("/api/posts/{postId}", postId).principal(() -> Long.toString(anotherUserId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.likedByMe").value(false));

        // given: 대상 게시글의 추천을 취소한다.
        jdbcTemplate.update("DELETE FROM post_likes WHERE post_id = ? AND user_id = ?", postId, author.getUserId());

        // when & then: 추천을 취소한 사용자가 다시 조회한다.
        mvc.perform(get("/api/posts/{postId}", postId).principal(() -> author.getUserId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.likedByMe").value(false));
    }

    @Test
    @DisplayName("게시글 수정이 커밋된 뒤 상세조회하면 새 제목과 본문, 교체된 첨부파일을 반환한다")
    void reflectsCommittedPostAndAttachmentChanges() throws Exception {
        // given: 기존 첨부파일을 연결한 게시글과 교체할 파일을 준비한다.
        Attachment originalAttachment = saveImage("before.png", 1_024L);
        Attachment replacementAttachment = saveImage("after.png", 2_048L);
        long postId = createPost(List.of(originalAttachment.getFileId()));
        String originalUrl = "https://example.com/before.png";
        String replacementUrl = "https://example.com/after.png";
        given(s3StorageClient.createAttachmentAccessUrl(originalAttachment.getStorageKey())).willReturn(originalUrl);
        given(s3StorageClient.createAttachmentAccessUrl(replacementAttachment.getStorageKey()))
                .willReturn(replacementUrl);

        ResultActions originalResponse = mvc.perform(get("/api/posts/{postId}", postId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value(TITLE))
                .andExpect(jsonPath("$.content").value(CONTENT));
        expectSingleAttachment(originalResponse, originalAttachment, originalUrl);

        // given: 제목, 본문, 첨부 연결을 같은 트랜잭션에서 수정하고 커밋한다.
        String updatedTitle = "수정된 제목";
        String updatedContent = "수정된 본문";
        new TransactionTemplate(transactionManager).executeWithoutResult(transaction -> {
            jdbcTemplate.update("UPDATE posts SET title = ?, content = ? WHERE post_id = ?",
                    updatedTitle, updatedContent, postId);
            jdbcTemplate.update("UPDATE files SET post_id = NULL WHERE file_id = ?",
                    originalAttachment.getFileId());
            jdbcTemplate.update("UPDATE files SET post_id = ? WHERE file_id = ?",
                    postId, replacementAttachment.getFileId());
        });

        // when
        ResultActions response = mvc.perform(get("/api/posts/{postId}", postId));

        // then
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value(updatedTitle))
                .andExpect(jsonPath("$.content").value(updatedContent));
        expectSingleAttachment(response, replacementAttachment, replacementUrl);
    }

    private long createPost(List<Long> fileIds) {
        long postId = postContentService.createPost(
                author.getUserId(), new PostCreateRequest(TITLE, CONTENT, fileIds)
        ).postId();
        createdPostIds.add(postId);
        return postId;
    }

    private Attachment saveImage(String filename, long sizeBytes) {
        long uploadRequestId = ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE);
        String storageKey = "uploads/" + UUID.randomUUID() + "/" + filename;
        Attachment attachment = attachmentRepository.save(new Attachment(
                uploadRequestId, author.getUserId(), filename, storageKey, FileType.IMAGE, "image/png", sizeBytes
        ));
        createdFileIds.add(attachment.getFileId());
        return attachment;
    }

    private void expectSingleAttachment(ResultActions response, Attachment attachment, String accessUrl) throws Exception {
        response.andExpect(jsonPath("$.attachments.length()").value(1))
                .andExpect(jsonPath("$.attachments[0].fileId").value(is(attachment.getFileId()), Long.class))
                .andExpect(jsonPath("$.attachments[0].fileType").value(attachment.getFileType().name()))
                .andExpect(jsonPath("$.attachments[0].originalFilename").value(attachment.getOriginalFilename()))
                .andExpect(jsonPath("$.attachments[0].sizeBytes").value(is(attachment.getSizeBytes()), Long.class))
                .andExpect(jsonPath("$.attachments[0].accessUrl").value(accessUrl));
    }
}
