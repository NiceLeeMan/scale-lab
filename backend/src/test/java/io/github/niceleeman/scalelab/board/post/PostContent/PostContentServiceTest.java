package io.github.niceleeman.scalelab.board.post.PostContent;

import io.github.niceleeman.scalelab.board.attachment.domain.FileType;
import io.github.niceleeman.scalelab.board.attachment.infra.persist.entity.Attachment;
import io.github.niceleeman.scalelab.board.post.api.dto.PostCreateRequest;
import io.github.niceleeman.scalelab.board.post.api.dto.PostCreateResponse;
import io.github.niceleeman.scalelab.board.post.application.PostContentService;
import io.github.niceleeman.scalelab.board.post.application.validator.PostContentValidator;
import io.github.niceleeman.scalelab.board.post.infra.persist.entity.Post;
import io.github.niceleeman.scalelab.board.post.infra.persist.repository.PostContentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

public class PostContentServiceTest {

    private PostContentRepository postContentRepository;
    private PostContentValidator validator;
    private PostContentService postContentService;

    @BeforeEach
    void setUp() {
        postContentRepository = mock(PostContentRepository.class);
        validator = mock(PostContentValidator.class);
        postContentService = new PostContentService(postContentRepository, validator);
    }

    @Test
    @DisplayName("첨부파일 없이 게시글을 생성하고 저장된 게시글 정보를 반환한다")
    void createsPostWithoutAttachments() {
        //given 첨부파일이 없는 게시글 데이터를 준비한다

        //given_1 : 게시글 생성 요청자 데이터 준비
        Long userId = 1L;
        String nickname = "테스트유저";
        PostCreateRequest request = new PostCreateRequest("테스트 제목", "테스트 본문", List.of());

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
        PostCreateResponse response = postContentService.createPost(userId, nickname, request);
        
        // then 응답으로 반환된 게시글 정보를 확인한다.
        assertEquals(expectedPostId, response.postId());
        assertEquals(expectedCreatedAt, response.createdAt());
    }

    @Test
    @DisplayName("게시글을 생성하고 첨부파일 두 개를 모두 연결한다")
    void createsPostAndLinksBothAttachments() {
        // given_1 첨부파일 두 개를 포함한 게시글 요청을 준비한다.
        Long userId = 1L;
        String nickname = "테스트유저";
        PostCreateRequest request = new PostCreateRequest("테스트 제목", "테스트 본문", List.of(11L, 12L));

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
        postContentService.createPost(userId, nickname, request);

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

        // given_2 첨부파일 검증이 예외를 던지도록 설정한다.
        IllegalArgumentException expectedException = new IllegalArgumentException("존재하지 않는 첨부파일이 포함되어 있습니다.");
        given(validator.findAndValidateAttachments(userId, request.fileIds())).willThrow(expectedException);

        // when 게시글 생성을 요청하고 발생한 예외를 받는다.
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> postContentService.createPost(userId, nickname, request)
        );

        // then 검증 예외가 그대로 전달되고 저장 호출이 없었는지 확인한다.
        assertSame(expectedException, exception);
        verify(postContentRepository, never()).save(any(Post.class));
    }
}
