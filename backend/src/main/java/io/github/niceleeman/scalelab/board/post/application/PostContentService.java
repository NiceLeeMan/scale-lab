package io.github.niceleeman.scalelab.board.post.application;

import io.github.niceleeman.scalelab.board.attachment.domain.AttachmentErrorCode;
import io.github.niceleeman.scalelab.board.attachment.domain.AttachmentException;
import io.github.niceleeman.scalelab.board.attachment.domain.FileDeletionReason;
import io.github.niceleeman.scalelab.board.attachment.infra.persist.entity.Attachment;
import io.github.niceleeman.scalelab.board.attachment.infra.persist.repository.AttachmentRepository;
import io.github.niceleeman.scalelab.board.attachment.infra.persist.repository.FileDeletionTaskRepository;
import io.github.niceleeman.scalelab.board.post.api.dto.PostCreateRequest;
import io.github.niceleeman.scalelab.board.post.api.dto.PostCreateResponse;
import io.github.niceleeman.scalelab.board.post.api.dto.PostUpdateRequest;
import io.github.niceleeman.scalelab.board.post.application.validator.PostContentValidator;
import io.github.niceleeman.scalelab.board.post.domain.PostErrorCode;
import io.github.niceleeman.scalelab.board.post.domain.PostException;
import io.github.niceleeman.scalelab.board.post.infra.persist.entity.Post;
import io.github.niceleeman.scalelab.board.post.infra.persist.repository.PostContentRepository;
import io.github.niceleeman.scalelab.global.exception.RequestAuthenticationException;
import io.github.niceleeman.scalelab.user.infra.persist.entity.User;
import io.github.niceleeman.scalelab.user.infra.persist.repository.UserRepository;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class PostContentService {

    private final PostContentRepository postContentRepository;
    private final PostContentValidator validator;
    private final FileDeletionTaskRepository fileDeletionTaskRepository;
    private final AttachmentRepository attachmentRepository;
    private final UserRepository userRepository;

    public PostContentService(PostContentRepository postContentRepository,
                              PostContentValidator validator,
                              FileDeletionTaskRepository fileDeletionTaskRepository,
                              AttachmentRepository attachmentRepository,
                              UserRepository userRepository) {
        this.postContentRepository = postContentRepository;
        this.validator = validator;
        this.fileDeletionTaskRepository = fileDeletionTaskRepository;
        this.attachmentRepository = attachmentRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public PostCreateResponse createPost(
            Long userId,
            PostCreateRequest request
    ) {
        User author = userRepository.findById(userId)
                .orElseThrow(RequestAuthenticationException::required);

        // 1. 첨부파일이 있다면 조회하여 소유권과 연결 가능 여부를 검증한다.
        List<Attachment> attachments = validator.findAndValidateAttachments(userId,request.fileIds());

        // 2. 게시글을 생성하고 저장한다.
        Post post = postContentRepository.save(
                new Post(userId, author.getNickname(), request.title(), request.content())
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

    @Transactional
    public Long updatePost(Long postId, Long requesterId, PostUpdateRequest request) {
        Post post = postContentRepository.findById(postId)
                .orElseThrow(() -> new PostException(PostErrorCode.POST_NOT_FOUND));

        if (post.getUserId() == null || !post.getUserId().equals(requesterId)) {
            throw new PostException(PostErrorCode.POST_UPDATE_ACCESS_DENIED);
        }

        updateAttachments(postId, requesterId, request.fileIds());

        int updatedRows = postContentRepository.updateContent(postId, requesterId, request.title(), request.content());
        if (updatedRows == 0) {
            throw new PostException(PostErrorCode.POST_NOT_FOUND);
        }

        return postId;
    }

    private void updateAttachments(Long postId, Long requesterId, List<Long> fileIds) {
        // 1. 최종 첨부 목록을 조회·검증하고, 추가·제거할 파일을 구분한다.
        List<Attachment> current = attachmentRepository.findAllByPostId(postId);
        List<Attachment> attachments = attachmentRepository.findAllById(fileIds);
        validator.validateFinalAttachments(requesterId, postId, fileIds, attachments);
        List<Attachment> added = attachments.stream()
                .filter(attachment -> attachment.getPostId() == null)
                .toList();
        List<String> addedStorageKeys = added.stream().map(Attachment::getStorageKey).toList();
        if (!addedStorageKeys.isEmpty() && fileDeletionTaskRepository.existsByStorageKeyIn(addedStorageKeys)) {
            throw new AttachmentException(AttachmentErrorCode.FILE_NOT_ATTACHABLE);
        }
        List<Attachment> removed = current.stream()
                .filter(attachment -> !fileIds.contains(attachment.getFileId()))
                .toList();

        // 2. 제거할 파일의 원본 정리 작업을 등록한 뒤 첨부 메타데이터를 삭제한다.
        if (!removed.isEmpty()) {
            List<Long> removedIds = removed.stream().map(Attachment::getFileId).toList();
            fileDeletionTaskRepository.insertDeletionTasksForAttachments(
                    postId, removedIds, FileDeletionReason.ATTACHMENT_REMOVED.name());
            attachmentRepository.deleteAll(removed);
        }

        // 3. 최종 목록 중 새로 추가된 미연결 파일만 게시글에 연결한다.
        for (Attachment attachment : added) {
            attachment.attachToPost(postId);
        }
    }

    @Transactional
    public Long deletePost(Long postId, Long requesterId) {
        Post post = postContentRepository.findById(postId)
                .orElseThrow(() -> new PostException(PostErrorCode.POST_NOT_FOUND));

        if (post.getUserId() == null || !post.getUserId().equals(requesterId)) {
            throw new PostException(PostErrorCode.POST_ACCESS_DENIED);
        }

        fileDeletionTaskRepository.insertDeletionTasksForPostAttachments(postId, FileDeletionReason.POST_DELETED.name());
        postContentRepository.delete(post);
        return postId;
    }
}
