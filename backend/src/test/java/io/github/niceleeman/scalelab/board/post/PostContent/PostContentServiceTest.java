package io.github.niceleeman.scalelab.board.post.PostContent;

import io.github.niceleeman.scalelab.board.attachment.domain.FileDeletionReason;
import io.github.niceleeman.scalelab.board.attachment.domain.FileType;
import io.github.niceleeman.scalelab.board.attachment.infra.persist.entity.Attachment;
import io.github.niceleeman.scalelab.board.attachment.infra.persist.repository.AttachmentRepository;
import io.github.niceleeman.scalelab.board.attachment.infra.persist.repository.FileDeletionTaskRepository;
import io.github.niceleeman.scalelab.board.post.api.controller.PostContentController;
import io.github.niceleeman.scalelab.board.post.api.dto.PostCreateRequest;
import io.github.niceleeman.scalelab.board.post.api.dto.PostCreateResponse;
import io.github.niceleeman.scalelab.board.post.api.dto.PostUpdateRequest;
import io.github.niceleeman.scalelab.board.post.application.PostContentService;
import io.github.niceleeman.scalelab.board.post.application.validator.PostContentValidator;
import io.github.niceleeman.scalelab.board.post.domain.PostErrorCode;
import io.github.niceleeman.scalelab.board.post.domain.PostException;
import io.github.niceleeman.scalelab.board.post.infra.persist.entity.Post;
import io.github.niceleeman.scalelab.board.post.infra.persist.repository.PostContentRepository;
import io.github.niceleeman.scalelab.global.exception.GlobalExceptionHandler;
import io.github.niceleeman.scalelab.global.exception.RequestAuthenticationException;
import io.github.niceleeman.scalelab.user.infra.persist.entity.User;
import io.github.niceleeman.scalelab.user.infra.persist.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.json.JsonMapper;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class PostContentServiceTest {

    private PostContentRepository postContentRepository;
    private PostContentValidator validator;
    private FileDeletionTaskRepository fileDeletionTaskRepository;
    private AttachmentRepository attachmentRepository;
    private UserRepository userRepository;
    private PostContentService postContentService;

    @BeforeEach
    void setUp() {
        postContentRepository = mock(PostContentRepository.class);
        validator = mock(PostContentValidator.class);
        fileDeletionTaskRepository = mock(FileDeletionTaskRepository.class);
        attachmentRepository = mock(AttachmentRepository.class);
        userRepository = mock(UserRepository.class);
        postContentService = new PostContentService(
                postContentRepository, validator, fileDeletionTaskRepository, attachmentRepository, userRepository);
    }

    @Test
    @DisplayName("첨부파일 없이 게시글을 생성하고 저장된 게시글 정보를 반환한다")
    void createsPostWithoutAttachments() {
        //given 첨부파일이 없는 게시글 데이터를 준비한다

        //given_1 : 게시글 생성 요청자 데이터 준비
        Long userId = 1L;
        String nickname = "테스트유저";
        PostCreateRequest request = new PostCreateRequest("테스트 제목", "테스트 본문", List.of());
        given(userRepository.findById(userId)).willReturn(Optional.of(new User(nickname)));

        //given_2: 저장이 성공했다고 가정하고, save()가 반환할 결과를 미리 설정
        Long expectedPostId = 42L;
        OffsetDateTime expectedCreatedAt = OffsetDateTime.parse("2026-01-01T00:00:00Z");
        Post savedPost = mock(Post.class);
        given(savedPost.getPostId()).willReturn(expectedPostId);
        given(savedPost.getCreatedAt()).willReturn(expectedCreatedAt);

        // given_3 첨부 검증은 빈 목록을 반환하고, 저장소는 미리 준비한 저장 결과를 반환하도록 설정
        given(validator.findAndValidateAttachments(userId, request.fileIds())).willReturn(List.of());
        given(postContentRepository.save(any(Post.class))).willReturn(savedPost);

        // when 게시글을 생성한다.
        PostCreateResponse response = postContentService.createPost(userId, request);
        
        // then 응답으로 반환된 게시글 정보를 확인한다.
        assertEquals(expectedPostId, response.postId());
        assertEquals(expectedCreatedAt, response.createdAt());
        ArgumentCaptor<Post> postCaptor = ArgumentCaptor.forClass(Post.class);
        verify(postContentRepository).save(postCaptor.capture());
        assertEquals(userId, postCaptor.getValue().getUserId());
        assertEquals(nickname, postCaptor.getValue().getNickname());
    }

    @Test
    @DisplayName("게시글을 생성하고 첨부파일 두 개를 모두 연결한다")
    void createsPostAndLinksBothAttachments() {
        // given_1 첨부파일 두 개를 포함한 게시글 요청을 준비한다.
        Long userId = 1L;
        String nickname = "테스트유저";
        PostCreateRequest request = new PostCreateRequest("테스트 제목", "테스트 본문", List.of(11L, 12L));
        given(userRepository.findById(userId)).willReturn(Optional.of(new User(nickname)));

        // given_2 검증을 통과할 첨부파일과 저장된 게시글을 준비한다.
        Attachment firstAttachment = new Attachment(
                101L, userId, "first.png", "uploads/first.png", FileType.IMAGE, "image/png", 1_024L
        );
        Attachment secondAttachment = new Attachment(
                102L, userId, "second.png", "uploads/second.png", FileType.IMAGE, "image/png", 2_048L
        );
        Long expectedPostId = 42L;
        Post savedPost = mock(Post.class);
        given(savedPost.getPostId()).willReturn(expectedPostId);

        // given_3 검증기와 저장소가 준비한 결과를 반환하도록 설정한다.
        given(validator.findAndValidateAttachments(userId, request.fileIds()))
                .willReturn(List.of(firstAttachment, secondAttachment));
        given(postContentRepository.save(any(Post.class))).willReturn(savedPost);

        // when 게시글을 생성한다.
        postContentService.createPost(userId, request);

        // then 두 첨부파일에 저장된 게시글 ID가 설정됐는지 확인한다.
        assertEquals(expectedPostId, firstAttachment.getPostId());
        assertEquals(expectedPostId, secondAttachment.getPostId());
    }

    @Test
    @DisplayName("첨부파일 검증에 실패하면 게시글을 저장하지 않는다")
    void skipsPostSaveWhenAttachmentValidationFails() {
        // given_1 존재하지 않는 첨부파일 ID가 포함된 게시글 요청을 준비한다.
        Long userId = 1L;
        String nickname = "테스트유저";
        PostCreateRequest request = new PostCreateRequest("테스트 제목", "테스트 본문", List.of(99L));
        given(userRepository.findById(userId)).willReturn(Optional.of(new User(nickname)));

        // given_2 첨부파일 검증이 예외를 던지도록 설정한다.
        IllegalArgumentException expectedException = new IllegalArgumentException("존재하지 않는 첨부파일이 포함되어 있습니다.");
        given(validator.findAndValidateAttachments(userId, request.fileIds())).willThrow(expectedException);

        // when 게시글 생성을 요청하고 발생한 예외를 받는다.
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> postContentService.createPost(userId, request)
        );

        // then 검증 예외가 그대로 전달되고 저장 호출이 없었는지 확인한다.
        assertSame(expectedException, exception);
        verify(postContentRepository, never()).save(any(Post.class));
    }

    @Test
    @DisplayName("회원이 없으면 기존 인증 예외를 던지고 게시글 생성과 첨부 처리를 수행하지 않는다")
    void rejectsPostCreationWhenUserDoesNotExist() {
        Long userId = 7L;
        PostCreateRequest request = new PostCreateRequest("테스트 제목", "테스트 본문", List.of(11L));
        given(userRepository.findById(userId)).willReturn(Optional.empty());

        RequestAuthenticationException exception = assertThrows(RequestAuthenticationException.class,
                () -> postContentService.createPost(userId, request));

        assertEquals("AUTH_REQUIRED", exception.getCode());
        verifyNoInteractions(postContentRepository, validator, attachmentRepository, fileDeletionTaskRepository);
    }

    @Test
    @DisplayName("작성자가 제목과 본문을 수정하면 저장소에 변경 값을 전달하고 게시글 ID를 반환한다")
    void updatesPostWhenAuthorSubmitsValidText() {
        Long postId = 42L;
        Long authorId = 1L;
        Post post = new Post(authorId, "테스트유저", "기존 제목", "기존 본문");
        PostUpdateRequest request = new PostUpdateRequest("수정 제목", "수정 본문", List.of());
        given(postContentRepository.findById(postId)).willReturn(Optional.of(post));
        given(postContentRepository.updateContent(postId, authorId, request.title(), request.content())).willReturn(1);

        Long updatedPostId = postContentService.updatePost(postId, authorId, request);

        assertEquals(postId, updatedPostId);
        verify(postContentRepository).updateContent(postId, authorId, request.title(), request.content());
    }

    @Test
    @DisplayName("수정 시 기존 첨부를 유지하고 새 파일을 연결하며 제외한 첨부만 정리 대상으로 등록한다")
    void updatesPostWithKeptAddedAndRemovedAttachments() {
        Long postId = 42L;
        Long authorId = 1L;
        Post post = new Post(authorId, "테스트유저", "기존 제목", "기존 본문");
        Attachment kept = image(11L, authorId, postId);
        Attachment removed = image(12L, authorId, postId);
        Attachment added = image(13L, authorId, null);
        PostUpdateRequest request = new PostUpdateRequest("수정 제목", "수정 본문", List.of(11L, 13L));
        given(postContentRepository.findById(postId)).willReturn(Optional.of(post));
        given(attachmentRepository.findAllByPostId(postId)).willReturn(List.of(kept, removed));
        given(attachmentRepository.findAllById(request.fileIds())).willReturn(List.of(kept, added));
        given(postContentRepository.updateContent(postId, authorId, request.title(), request.content())).willReturn(1);

        Long updatedPostId = postContentService.updatePost(postId, authorId, request);

        assertEquals(postId, updatedPostId);
        assertEquals(postId, kept.getPostId());
        assertEquals(postId, added.getPostId());
        InOrder order = inOrder(fileDeletionTaskRepository, attachmentRepository);
        order.verify(fileDeletionTaskRepository).insertDeletionTasksForAttachments(
                postId, List.of(12L), FileDeletionReason.ATTACHMENT_REMOVED.name());
        order.verify(attachmentRepository).deleteAll(List.of(removed));
        verify(postContentRepository).updateContent(postId, authorId, request.title(), request.content());
    }

    private Attachment image(Long fileId, Long userId, Long postId) {
        Attachment attachment = new Attachment(
                fileId, userId, "image.png", "uploads/" + fileId, FileType.IMAGE, "image/png", 1_024L);
        ReflectionTestUtils.setField(attachment, "fileId", fileId);
        if (postId != null) {
            attachment.attachToPost(postId);
        }
        return attachment;
    }

    @ParameterizedTest
    @CsvSource({"false, 404, FILE_NOT_FOUND", "true, 409, FILE_NOT_ATTACHABLE"})
    @DisplayName("게시글 생성의 첨부파일 검증 실패는 기존 오류 코드로 응답한다")
    void returnsAttachmentErrorForInvalidCreation(boolean alreadyAttached, int expectedStatus,
                                                  String expectedCode) throws Exception {
        given(userRepository.findById(1L)).willReturn(Optional.of(new User("작성자")));
        given(attachmentRepository.findAllById(List.of(11L)))
                .willReturn(alreadyAttached ? List.of(image(11L, 1L, 42L)) : List.of());
        PostContentService service = new PostContentService(postContentRepository,
                new PostContentValidator(attachmentRepository), fileDeletionTaskRepository,
                attachmentRepository, userRepository);
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new PostContentController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        mvc.perform(post("/api/post/create")
                        .principal(() -> "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"제목","content":"본문","fileIds":[11]}
                                """))
                .andExpect(status().is(expectedStatus))
                .andExpect(jsonPath("$.code").value(expectedCode));

        verifyNoInteractions(postContentRepository, fileDeletionTaskRepository);
    }

    @ParameterizedTest
    @MethodSource("invalidTitles")
    @DisplayName("유효하지 않은 제목은 게시글 수정 요청에서 거부한다")
    void rejectsInvalidUpdateTitle(String title) throws Exception {
        assertInvalidUpdate(new PostUpdateRequest(title, "수정 본문", List.of()));
    }

    @ParameterizedTest
    @MethodSource("invalidContents")
    @DisplayName("유효하지 않은 본문은 게시글 수정 요청에서 거부한다")
    void rejectsInvalidUpdateContent(String content) throws Exception {
        assertInvalidUpdate(new PostUpdateRequest("수정 제목", content, List.of()));
    }

    private static Stream<String> invalidTitles() {
        return Stream.of(null, "", " \t ", "제".repeat(101));
    }

    private static Stream<String> invalidContents() {
        return Stream.of(null, "", " \t ", "본".repeat(501));
    }

    private void assertInvalidUpdate(PostUpdateRequest request) throws Exception {
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new PostContentController(postContentService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        mvc.perform(put("/api/post/{postId}", 42L)
                        .principal(() -> "1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JsonMapper.builder().build().writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));

        verifyNoInteractions(postContentRepository);
    }

    @Test
    @DisplayName("작성자가 삭제하면 첨부 정리 작업을 먼저 등록하고 게시글 ID를 반환한다")
    void deletesPostAfterRegisteringAttachmentDeletionTasks() {
        Long postId = 42L;
        Long authorId = 1L;
        Post post = new Post(authorId, "테스트유저", "테스트 제목", "테스트 본문");
        given(postContentRepository.findById(postId)).willReturn(Optional.of(post));

        Long deletedPostId = postContentService.deletePost(postId, authorId);

        assertEquals(postId, deletedPostId);
        InOrder order = inOrder(fileDeletionTaskRepository, postContentRepository);
        order.verify(fileDeletionTaskRepository)
                .insertDeletionTasksForPostAttachments(postId, FileDeletionReason.POST_DELETED.name());
        order.verify(postContentRepository).delete(post);
    }

    @Test
    @DisplayName("게시글이 없으면 POST_NOT_FOUND를 던지고 정리 작업을 등록하거나 삭제하지 않는다")
    void throwsPostNotFoundWhenPostDoesNotExist() {
        Long postId = 42L;
        Long requesterId = 1L;
        given(postContentRepository.findById(postId)).willReturn(Optional.empty());

        PostException exception = assertThrows(PostException.class,
                () -> postContentService.deletePost(postId, requesterId));

        assertEquals(PostErrorCode.POST_NOT_FOUND, exception.getErrorCode());
        verifyNoInteractions(fileDeletionTaskRepository);
        verify(postContentRepository, never()).delete(any(Post.class));
    }

    @Test
    @DisplayName("첨부 정리 작업 등록에 실패하면 예외를 전달하고 게시글을 삭제하지 않는다")
    void skipsPostDeletionWhenTaskRegistrationFails() {
        Long postId = 42L;
        Long authorId = 1L;
        Post post = new Post(authorId, "테스트유저", "테스트 제목", "테스트 본문");
        given(postContentRepository.findById(postId)).willReturn(Optional.of(post));
        DataIntegrityViolationException registrationFailure = new DataIntegrityViolationException("작업 등록 실패");
        willThrow(registrationFailure).given(fileDeletionTaskRepository)
                .insertDeletionTasksForPostAttachments(postId, FileDeletionReason.POST_DELETED.name());

        DataIntegrityViolationException exception = assertThrows(DataIntegrityViolationException.class,
                () -> postContentService.deletePost(postId, authorId));

        assertSame(registrationFailure, exception);
        verify(postContentRepository, never()).delete(any(Post.class));
    }
}
