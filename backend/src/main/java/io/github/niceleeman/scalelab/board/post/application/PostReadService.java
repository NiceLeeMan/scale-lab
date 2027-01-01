package io.github.niceleeman.scalelab.board.post.application;

import io.github.niceleeman.scalelab.board.attachment.infra.persist.repository.AttachmentRepository;
import io.github.niceleeman.scalelab.board.attachment.infra.storage.S3StorageClient;
import io.github.niceleeman.scalelab.board.post.api.dto.PostDetailResponse;
import io.github.niceleeman.scalelab.board.post.api.dto.PostListResponse;
import io.github.niceleeman.scalelab.board.post.domain.PostErrorCode;
import io.github.niceleeman.scalelab.board.post.domain.PostException;
import io.github.niceleeman.scalelab.board.post.infra.persist.entity.Post;
import io.github.niceleeman.scalelab.board.post.infra.persist.projection.PostListProjection;
import io.github.niceleeman.scalelab.board.post.infra.persist.repository.PostLikeRepository;
import io.github.niceleeman.scalelab.board.post.infra.persist.repository.PostReadRepository;
import io.github.niceleeman.scalelab.global.exception.InvalidInputException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.IntStream;

@Service
public class PostReadService {

    private static final Logger log = LoggerFactory.getLogger(PostReadService.class);

    private static final int PAGE_SIZE = 50;
    private static final int MAX_PAGE_NUMBERS = 5;
    private static final int FETCH_SIZE = (MAX_PAGE_NUMBERS - 1) * PAGE_SIZE + 1;

    private final PostReadRepository postReadRepository;
    private final PostLikeRepository postLikeRepository;
    private final AttachmentRepository attachmentRepository;
    private final S3StorageClient s3StorageClient;
    private final PostViewCounter postViewCounter;

    public PostReadService(
            PostReadRepository postReadRepository,
            PostLikeRepository postLikeRepository,
            AttachmentRepository attachmentRepository,
            S3StorageClient s3StorageClient,
            PostViewCounter postViewCounter
    ) {
        this.postReadRepository = postReadRepository;
        this.postLikeRepository = postLikeRepository;
        this.attachmentRepository = attachmentRepository;
        this.s3StorageClient = s3StorageClient;
        this.postViewCounter = postViewCounter;
    }


    //메소드 리팩토링 필요할듯.
    public PostListResponse getPostList(Integer requestedPage, String sort) {
        int page = requestedPage == null ? 1 : requestedPage;
        if (page < 1 || (page - 1L) * PAGE_SIZE > Integer.MAX_VALUE) {
            throw new InvalidInputException();
        }

        PostSortType sortType;
        try {
            sortType = sort == null ? PostSortType.LATEST : PostSortType.valueOf(sort);
        } catch (IllegalArgumentException exception) {
            throw new InvalidInputException();
        }

        // 현재 페이지부터 최대 5개 페이지가 존재하는지 같은 조회 결과로 확인한다.
        Pageable pageable = new PostListPageRequest(page - 1, sortType.getSort());

        List<PostListProjection> posts = postReadRepository.getPostList(pageable);

        List<PostListResponse.Item> items = posts.stream()
                .limit(PAGE_SIZE)
                .map(post -> new PostListResponse.Item(
                        post.postId().toString(),
                        post.title(),
                        post.nickname(),
                        post.createdAt(),
                        post.viewCount(),
                        post.likeCount(),
                        post.commentCount()
                ))
                .toList();

        int pageCount = (posts.size() + PAGE_SIZE - 1) / PAGE_SIZE;
        List<Integer> pageNumbers = IntStream.range(0, pageCount)
                .mapToObj(index -> page + index)
                .toList();

        return new PostListResponse(items, page, sortType.name(), pageNumbers);
    }

    public PostDetailResponse getDetails(Long postId, Long userId) {

        //게시글 존재하는지 검증
        Post post = postReadRepository.findById(postId)
                .orElseThrow(() -> new PostException(PostErrorCode.POST_NOT_FOUND));

        //사용자가 게시글에 추천을 눌렀는지 여부파악.
        boolean likedByMe = isLikedByMe(post.getPostId(), userId);

        //해당 게시글에 연동된 첨부파일들 읽어오기.
        List<PostDetailResponse.AttachmentItem> attachments = getAttachmentDetails(post.getPostId());

        PostDetailResponse response = PostDetailResponse.from(post, likedByMe, attachments);

        try {
            postViewCounter.recordPostView(post.getPostId());
        } catch (RuntimeException e) {
            log.warn("게시글 조회수 집계에 실패했습니다. postId={}", post.getPostId(), e);
        }
        return response;
    }


    private boolean isLikedByMe(Long postId, Long userId) {
        return userId != null && postLikeRepository.existsByPostIdAndUserId(postId, userId);
    }

    private List<PostDetailResponse.AttachmentItem> getAttachmentDetails(Long postId) {
        return attachmentRepository.findAllByPostId(postId).stream()
                .map(attachment -> new PostDetailResponse.AttachmentItem(
                        attachment.getFileId(),
                        attachment.getFileType(),
                        attachment.getOriginalFilename(),
                        attachment.getSizeBytes(),
                        s3StorageClient.createAttachmentAccessUrl(attachment.getStorageKey())
                ))
                .toList();
    }

    private static class PostListPageRequest extends PageRequest {

        private PostListPageRequest(int pageIndex, Sort sort) {
            super(pageIndex, FETCH_SIZE, sort);
        }

        @Override
        public long getOffset() {
            // 조회 개수는 201개지만, 페이지 이동 간격은 50개로 유지한다.
            return (long) getPageNumber() * PAGE_SIZE;
        }
    }
}
