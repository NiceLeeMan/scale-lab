package io.github.niceleeman.scalelab.board.post.PostContent;

import io.github.niceleeman.scalelab.board.attachment.domain.FileType;
import io.github.niceleeman.scalelab.board.attachment.infra.persist.entity.Attachment;
import io.github.niceleeman.scalelab.board.attachment.infra.persist.repository.AttachmentRepository;
import io.github.niceleeman.scalelab.board.post.api.dto.PostCreateRequest;
import io.github.niceleeman.scalelab.board.post.api.dto.PostCreateResponse;
import io.github.niceleeman.scalelab.board.post.application.PostContentService;
import io.github.niceleeman.scalelab.board.post.infra.persist.entity.Post;
import io.github.niceleeman.scalelab.board.post.infra.persist.repository.PostContentRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@MockitoBean(types = {S3Client.class, S3Presigner.class})
public class PostContentServiceIntegrationTest {

    @Autowired
    private PostContentService postContentService;

    @Autowired
    private PostContentRepository postContentRepository;

    @Autowired
    private AttachmentRepository attachmentRepository;

    @Test
    @DisplayName("게시글을 생성하고 첨부파일 두 개의 연결을 DB에 반영한다")
    void createsPostAndPersistsBothAttachmentLinks() {
        
        // given 같은 작성자 소유의 미연결 첨부파일 두 건을 저장한다.
        Long userId = 1L;
        long firstUploadRequestId = ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE);
        String storageKeyPrefix = "uploads/" + UUID.randomUUID() + "/";

        List<Attachment> savedAttachments = attachmentRepository.saveAll(List.of(
                new Attachment(firstUploadRequestId, userId, "first.png",
                        storageKeyPrefix + "first.png", FileType.IMAGE, "image/png", 1_024L),
                new Attachment(firstUploadRequestId + 1, userId, "second.png",
                        storageKeyPrefix + "second.png", FileType.IMAGE, "image/png", 2_048L)
        ));

        // given 저장된 첨부파일 ID로 게시글 생성 요청을 준비한다.
        String nickname = "테스트유저";
        List<Long> fileIds = savedAttachments.stream().map(Attachment::getFileId).toList();
        PostCreateRequest request = new PostCreateRequest("테스트 제목", "테스트 본문", fileIds);

        // when 게시글을 생성하고 응답을 받는다.
        PostCreateResponse response = postContentService.createPost(userId, nickname, request);

        // then DB에서 게시글과 첨부파일을 다시 조회해 두 첨부파일의 연결을 확인한다.
        Post savedPost = postContentRepository.findById(response.postId()).orElseThrow();
        List<Attachment> reloadedAttachments = attachmentRepository.findAllById(fileIds);

        assertEquals(2, reloadedAttachments.size());
        for (Attachment attachment : reloadedAttachments) {
            assertEquals(savedPost.getPostId(), attachment.getPostId());
        }
    }
}

















