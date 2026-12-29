package io.github.niceleeman.scalelab.board.comment.api.controller;

import io.github.niceleeman.scalelab.board.comment.api.dto.CommentListResponse;
import io.github.niceleeman.scalelab.board.comment.application.CommentReadService;
import io.github.niceleeman.scalelab.board.post.domain.PostErrorCode;
import io.github.niceleeman.scalelab.board.post.domain.PostException;
import io.github.niceleeman.scalelab.global.exception.GlobalExceptionHandler;
import io.github.niceleeman.scalelab.global.exception.InvalidInputException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.OffsetDateTime;
import java.util.List;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CommentReadControllerTest {

    private static final long POST_ID = 42L;
    private static final String COMMENT_PATH = "/api/posts/{postId}/comments";

    private final CommentReadService commentReadService = mock(CommentReadService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new CommentReadController(commentReadService))
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();

    @Test
    @DisplayName("비로그인 요청에 첫 페이지의 댓글 정보를 JSON으로 반환한다")
    void returnsFirstPageForAnonymousRequest() throws Exception {
        // given — 서비스가 댓글 1개와 첫 페이지 번호를 반환한다.
        String createdAt = "2026-12-27T01:15:30Z";
        CommentListResponse.Item item = new CommentListResponse.Item(
                "101", "7", "댓글 내용", "작성자", OffsetDateTime.parse(createdAt)
        );
        given(commentReadService.getCommentList(POST_ID, null))
                .willReturn(new CommentListResponse(List.of(item), 1, List.of(1)));

        // when — 인증 정보와 페이지 파라미터 없이 댓글 목록을 요청한다.
        ResultActions result = mvc.perform(get(COMMENT_PATH, POST_ID));

        // then — 서비스에는 생략된 페이지가 null로 전달되고 200과 댓글 필드가 반환된다.
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].commentId").value("101"))
                .andExpect(jsonPath("$.items[0].content").value("댓글 내용"))
                .andExpect(jsonPath("$.items[0].authorNickname").value("작성자"))
                .andExpect(jsonPath("$.items[0].createdAt").value(createdAt))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.pageNumbers.length()").value(1))
                .andExpect(jsonPath("$.pageNumbers[0]").value(1));
        verify(commentReadService).getCommentList(POST_ID, null);
    }

    @Test
    @DisplayName("명시한 페이지를 서비스에 전달하고 빈 목록을 JSON 배열로 반환한다")
    void returnsEmptyArraysForRequestedPage() throws Exception {
        // given — 서비스가 요청 페이지의 빈 댓글 목록과 빈 페이지 번호 목록을 반환한다.
        given(commentReadService.getCommentList(POST_ID, "4"))
                .willReturn(new CommentListResponse(List.of(), 4, List.of()));

        // when — page=4를 명시해 댓글 목록을 요청한다.
        ResultActions result = mvc.perform(get(COMMENT_PATH, POST_ID).queryParam("page", "4"));

        // then — 페이지 값이 그대로 전달되고 200과 두 빈 JSON 배열이 반환된다.
        result.andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray())
                .andExpect(jsonPath("$.items").isEmpty())
                .andExpect(jsonPath("$.page").value(4))
                .andExpect(jsonPath("$.pageNumbers").isArray())
                .andExpect(jsonPath("$.pageNumbers").isEmpty());
        verify(commentReadService).getCommentList(POST_ID, "4");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "0"})
    @DisplayName("서비스가 거부한 페이지는 400 INVALID_INPUT으로 응답한다")
    void returns400WhenServiceRejectsPage(String page) throws Exception {
        // given — 서비스가 명시적으로 전달된 빈 값 또는 0을 거부한다.
        given(commentReadService.getCommentList(POST_ID, page)).willThrow(new InvalidInputException());

        // when — 잘못된 페이지 값을 쿼리 파라미터로 보내 댓글 목록을 요청한다.
        ResultActions result = mvc.perform(get(COMMENT_PATH, POST_ID).queryParam("page", page));

        // then — 원래 값이 서비스에 전달되고 예외가 400 INVALID_INPUT 응답으로 변환된다.
        result.andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        verify(commentReadService).getCommentList(POST_ID, page);
    }

    @Test
    @DisplayName("게시글이 없으면 404 POST_NOT_FOUND로 응답한다")
    void returns404WhenPostDoesNotExist() throws Exception {
        // given — 서비스가 게시글을 찾지 못해 POST_NOT_FOUND 예외를 던진다.
        given(commentReadService.getCommentList(POST_ID, null))
                .willThrow(new PostException(PostErrorCode.POST_NOT_FOUND));

        // when — 존재하지 않는 게시글의 댓글 목록을 요청한다.
        ResultActions result = mvc.perform(get(COMMENT_PATH, POST_ID));

        // then — 예외가 404 POST_NOT_FOUND 응답으로 변환된다.
        result.andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("POST_NOT_FOUND"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "abc"})
    @DisplayName("잘못된 게시글 ID는 서비스를 호출하기 전에 거부한다")
    void returns400ForInvalidPostId(String postId) throws Exception {
        // given — 게시글 ID가 0, 음수 또는 숫자가 아닌 값인 요청을 준비한다.
        MockHttpServletRequestBuilder request = get(COMMENT_PATH, postId);

        // when — 해당 게시글 ID로 댓글 목록을 요청한다.
        ResultActions result = mvc.perform(request);

        // then — HTTP 인자 처리에서 400 INVALID_INPUT으로 응답하고 서비스는 호출하지 않는다.
        result.andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        verifyNoInteractions(commentReadService);
    }
}
