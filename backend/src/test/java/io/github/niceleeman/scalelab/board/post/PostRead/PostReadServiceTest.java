package io.github.niceleeman.scalelab.board.post.PostRead;

import io.github.niceleeman.scalelab.board.attachment.domain.FileType;
import io.github.niceleeman.scalelab.board.attachment.infra.persist.entity.Attachment;
import io.github.niceleeman.scalelab.board.attachment.infra.persist.repository.AttachmentRepository;
import io.github.niceleeman.scalelab.board.attachment.infra.storage.S3StorageClient;
import io.github.niceleeman.scalelab.board.post.api.controller.PostReadController;
import io.github.niceleeman.scalelab.board.post.api.dto.PostDetailResponse;
import io.github.niceleeman.scalelab.board.post.api.dto.PostListResponse;
import io.github.niceleeman.scalelab.board.post.application.PostReadService;
import io.github.niceleeman.scalelab.board.post.application.PostViewCounter;
import io.github.niceleeman.scalelab.board.post.domain.PostErrorCode;
import io.github.niceleeman.scalelab.board.post.domain.PostException;
import io.github.niceleeman.scalelab.board.post.infra.persist.entity.Post;
import io.github.niceleeman.scalelab.board.post.infra.persist.projection.PostListProjection;
import io.github.niceleeman.scalelab.board.post.infra.persist.repository.PostLikeRepository;
import io.github.niceleeman.scalelab.board.post.infra.persist.repository.PostReadRepository;
import io.github.niceleeman.scalelab.global.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.data.domain.Pageable;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class PostReadServiceTest {

    private PostReadRepository postReadRepository;
    private PostLikeRepository postLikeRepository;
    private AttachmentRepository attachmentRepository;
    private S3StorageClient s3StorageClient;
    private PostViewCounter postViewCounter;
    private PostReadService postReadService;

    @BeforeEach
    void setUp() {
        postReadRepository = mock(PostReadRepository.class);
        postLikeRepository = mock(PostLikeRepository.class);
        attachmentRepository = mock(AttachmentRepository.class);
        s3StorageClient = mock(S3StorageClient.class);
        postViewCounter = mock(PostViewCounter.class);
        postReadService = new PostReadService(
                postReadRepository, postLikeRepository, attachmentRepository, s3StorageClient, postViewCounter
        );
    }

    @Test
    @DisplayName("현재 페이지부터 5개 페이지가 존재하면 게시글 50개와 페이지 번호 5개를 반환한다")
    void returnsFivePageNumbersWhenEnoughPostsExist() {
        // given: 1페이지부터 게시글 201개가 조회된다고 가정한다.
        int page = 1;
        String sort = "LATEST";
        List<PostListProjection> posts = createPosts(1, 201);
        given(postReadRepository.getPostList(any(Pageable.class))).willReturn(posts);

        // when: 게시글 목록을 조회한다.
        PostListResponse response = postReadService.getPostList(page, sort);

        // then: 처음 50개 게시글과 현재 페이지부터 5개의 페이지 번호를 반환한다.
        assertEquals(50, response.items().size());
        assertEquals("1", response.items().getFirst().postId());
        assertEquals("50", response.items().getLast().postId());
        assertEquals(List.of(1, 2, 3, 4, 5), response.pageNumbers());
        assertEquals(page, response.page());
        assertEquals(sort, response.sort());
    }

    @Test
    @DisplayName("현재 페이지부터 5개 미만의 페이지가 존재하면 실제 존재하는 페이지 번호만 반환한다")
    void returnsOnlyExistingPageNumbersWhenFewerThanFivePagesExist() {
        // given: 2페이지부터 게시글 120개가 조회된다고 가정한다.
        int page = 2;
        String sort = "VIEWS";
        List<PostListProjection> posts = createPosts(51, 120);
        given(postReadRepository.getPostList(any(Pageable.class))).willReturn(posts);

        // when: 게시글 목록을 조회한다.
        PostListResponse response = postReadService.getPostList(page, sort);

        // then: 처음 50개 게시글과 실제 존재하는 2~4페이지 번호를 반환한다.
        assertEquals(50, response.items().size());
        assertEquals("51", response.items().getFirst().postId());
        assertEquals("100", response.items().getLast().postId());
        assertEquals(List.of(2, 3, 4), response.pageNumbers());
        assertEquals(page, response.page());
        assertEquals(sort, response.sort());
    }

    @Test
    @DisplayName("상세 응답에 게시글 정보, 추천 여부, 첨부파일 접근 URL을 담는다")
    void returnsPostDetailsWithAttachmentAndCurrentLike() {
        // given: 첨부파일이 있는 게시글의 추천 여부가 첫 조회와 두 번째 조회에서 달라진다.
        long postId = 1L;
        long userId = 5L;
        String storageKey = "files/photo.png";
        OffsetDateTime createdAt = OffsetDateTime.parse("2026-01-01T00:00:00Z");
        Post post = mockPostWithDetails(postId, createdAt);
        Attachment attachment = mockImageAttachment(storageKey);

        given(postReadRepository.findById(postId)).willReturn(Optional.of(post));
        given(postLikeRepository.existsByPostIdAndUserId(postId, userId)).willReturn(true, false);
        given(attachmentRepository.findAllByPostId(postId)).willReturn(List.of(attachment));
        given(s3StorageClient.createAttachmentAccessUrl(storageKey)).willReturn("https://example.com/photo.png");

        // when
        PostDetailResponse response = postReadService.getDetails(postId, userId);

        // then
        assertEquals(new PostDetailResponse(
                "1", 2L, "테스트 제목", "테스트 본문", "테스트 작성자", createdAt, 8L, 3L, 4L, true,
                List.of(new PostDetailResponse.AttachmentItem(
                        6L, FileType.IMAGE, "photo.png", 123L, "https://example.com/photo.png"
                ))
        ), response);

        // when & then: 다시 조회하면 바뀐 추천 여부를 반환하고 조회수 집계를 한 번 더 호출한다.
        assertFalse(postReadService.getDetails(postId, userId).likedByMe());
        verify(postViewCounter, times(2)).recordPostView(postId);
    }

    @Test
    @DisplayName("비로그인 상세조회는 추천 쿼리를 생략하고 조회수 집계가 실패해도 성공한다")
    void returnsAnonymousDetailsWhenRecordingViewFails() {
        // given: 첨부파일이 없는 게시글에서 조회수 집계가 실패한다.
        Post post = mock(Post.class);
        given(post.getPostId()).willReturn(1L);
        given(postReadRepository.findById(1L)).willReturn(Optional.of(post));
        given(attachmentRepository.findAllByPostId(1L)).willReturn(List.of());
        doThrow(new IllegalStateException("조회수 집계 실패")).when(postViewCounter).recordPostView(1L);

        // when
        PostDetailResponse response = postReadService.getDetails(1L, null);

        // then
        assertFalse(response.likedByMe());
        assertTrue(response.attachments().isEmpty());
        verifyNoInteractions(postLikeRepository, s3StorageClient);
    }

    @Test
    @DisplayName("존재하지 않는 게시글은 나머지 정보를 조회하거나 조회수를 올리지 않는다")
    void stopsWhenPostDoesNotExist() throws Exception {
        // given
        given(postReadRepository.findById(1L)).willReturn(Optional.empty());

        // when & then
        PostException exception = assertThrows(PostException.class, () -> postReadService.getDetails(1L, 5L));
        assertEquals(PostErrorCode.POST_NOT_FOUND, exception.getErrorCode());
        mockMvc().perform(get("/api/posts/1"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("POST_NOT_FOUND"));

        // then: 게시글 조회에 실패하면 후속 작업을 호출하지 않는다.
        verifyNoInteractions(postLikeRepository, attachmentRepository, s3StorageClient, postViewCounter);
    }

    @ParameterizedTest
    @ValueSource(strings = {"invalid", "", "2147483648", "-1", "0", "42949674"})
    @DisplayName("페이지 형식 또는 범위가 잘못되면 400 INVALID_INPUT을 반환한다")
    void rejectsInvalidPage(String page) throws Exception {
        mockMvc().perform(get("/api/posts").param("page", page))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));

        verifyNoInteractions(postReadRepository);
    }

    @ParameterizedTest
    @ValueSource(strings = {"invalid", "latest", ""})
    @DisplayName("정렬 값이 잘못되면 400 INVALID_INPUT을 반환한다")
    void rejectsInvalidSort(String sort) throws Exception {
        mockMvc().perform(get("/api/posts").param("sort", sort))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));

        verifyNoInteractions(postReadRepository);
    }

    private MockMvc mockMvc() {
        return MockMvcBuilders.standaloneSetup(new PostReadController(postReadService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    private Post mockPostWithDetails(long postId, OffsetDateTime createdAt) {
        Post post = mock(Post.class);
        given(post.getPostId()).willReturn(postId);
        given(post.getUserId()).willReturn(2L);
        given(post.getTitle()).willReturn("테스트 제목");
        given(post.getContent()).willReturn("테스트 본문");
        given(post.getNickname()).willReturn("테스트 작성자");
        given(post.getCreatedAt()).willReturn(createdAt);
        given(post.getViewCount()).willReturn(8L);
        given(post.getLikeCount()).willReturn(3L);
        given(post.getCommentCount()).willReturn(4L);
        return post;
    }

    private Attachment mockImageAttachment(String storageKey) {
        Attachment attachment = mock(Attachment.class);
        given(attachment.getFileId()).willReturn(6L);
        given(attachment.getFileType()).willReturn(FileType.IMAGE);
        given(attachment.getOriginalFilename()).willReturn("photo.png");
        given(attachment.getSizeBytes()).willReturn(123L);
        given(attachment.getStorageKey()).willReturn(storageKey);
        return attachment;
    }

    private List<PostListProjection> createPosts(int firstPostId, int count) {
        return IntStream.range(firstPostId, firstPostId + count)
                .mapToObj(id -> new PostListProjection(
                        (long) id, "테스트 제목", "테스트 작성자",
                        OffsetDateTime.parse("2026-01-01T00:00:00Z"),
                        0L, 0L, 0L
                ))
                .toList();
    }
}
