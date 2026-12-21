package io.github.niceleeman.scalelab.board.post.application;

import io.github.niceleeman.scalelab.board.attachment.infra.persist.entity.Attachment;
import io.github.niceleeman.scalelab.board.attachment.infra.persist.repository.AttachmentRepository;
import io.github.niceleeman.scalelab.board.post.api.dto.PostCreateRequest;
import io.github.niceleeman.scalelab.board.post.api.dto.PostCreateResponse;
import io.github.niceleeman.scalelab.board.post.application.validator.PostContentValidator;
import io.github.niceleeman.scalelab.board.post.infra.persist.entity.Post;
import io.github.niceleeman.scalelab.board.post.infra.persist.repository.PostContentRepository;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class PostContentService {

    private final PostContentRepository postContentRepository;
    private final PostContentValidator validator;

    public PostContentService(PostContentRepository postContentRepository,
                              PostContentValidator validator) {
        this.postContentRepository = postContentRepository;
        this.validator = validator;
    }

    @Transactional
    public PostCreateResponse createPost(
            Long userId,
            String nickname,
            PostCreateRequest request
    ) {

        // 1. 첨부파일이 있다면 조회하여 소유권과 연결 가능 여부를 검증한다.
        List<Attachment> attachments = validator.findAndValidateAttachments(userId,request.fileIds());

        // 2. 게시글을 생성하고 저장한다.
        Post post = postContentRepository.save(
                new Post(userId, nickname, request.title(), request.content())
        );

        // 3. 검증한 첨부파일을 생성된 게시글과 연결한다.
        for (Attachment attachment : attachments) {
            attachment.attachToPost(post.getPostId());
        }

        // 4. 생성된 게시글 정보로 응답을 구성한다.
        return new PostCreateResponse(
                post.getPostId(),
                post.getCreatedAt()
        );
    }


}
