package io.github.niceleeman.scalelab.board.post.PostRead;

import io.github.niceleeman.scalelab.board.post.api.dto.PostListResponse;
import io.github.niceleeman.scalelab.board.post.application.PostReadService;
import io.github.niceleeman.scalelab.board.post.infra.persist.projection.PostListProjection;
import io.github.niceleeman.scalelab.board.post.infra.persist.repository.PostReadRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

public class PostReadServiceTest {

    private PostReadRepository postReadRepository;
    private PostReadService postReadService;

    @BeforeEach
    void setUp() {
        postReadRepository = mock(PostReadRepository.class);
        postReadService = new PostReadService(postReadRepository);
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
