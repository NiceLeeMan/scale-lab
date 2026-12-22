package io.github.niceleeman.scalelab.board.post.application;

import io.github.niceleeman.scalelab.board.post.api.dto.PostListResponse;
import io.github.niceleeman.scalelab.board.post.infra.persist.projection.PostListProjection;
import io.github.niceleeman.scalelab.board.post.infra.persist.repository.PostReadRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.IntStream;

@Service
public class PostReadService {

    private static final int PAGE_SIZE = 50;
    private static final int MAX_PAGE_NUMBERS = 5;
    private static final int FETCH_SIZE = (MAX_PAGE_NUMBERS - 1) * PAGE_SIZE + 1;

    private final PostReadRepository postReadRepository;

    public PostReadService(PostReadRepository postReadRepository) {
        this.postReadRepository = postReadRepository;
    }

    public PostListResponse getPostList(Integer requestedPage, String sort) {
        int page = requestedPage == null ? 1 : requestedPage;
        if (page < 1 || (page - 1L) * PAGE_SIZE > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("유효하지 않은 페이지 번호입니다.");
        }

        PostSortType sortType = sort == null
                ? PostSortType.LATEST
                : PostSortType.valueOf(sort);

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
