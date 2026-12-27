package io.github.niceleeman.scalelab.board.comment.api.controller;

import io.github.niceleeman.scalelab.board.comment.api.dto.CommentCreateRequest;
import io.github.niceleeman.scalelab.board.comment.api.dto.CommentCreateResponse;
import io.github.niceleeman.scalelab.board.comment.application.CommentContentService;
import io.github.niceleeman.scalelab.board.post.domain.PostErrorCode;
import io.github.niceleeman.scalelab.board.post.domain.PostException;
import io.github.niceleeman.scalelab.global.exception.GlobalExceptionHandler;
import io.github.niceleeman.scalelab.global.exception.InvalidInputException;
import io.github.niceleeman.scalelab.user.infra.persist.entity.User;
import io.github.niceleeman.scalelab.user.infra.persist.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.OffsetDateTime;
import java.util.Optional;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CommentContentControllerTest {

    private static final long AUTHOR_ID = 7L;
    private static final long POST_ID = 42L;
    private static final String COMMENT_PATH = "/api/posts/{postId}/comments";

    private final User author = new User("작성자");
    private final CommentContentService commentContentService = mock(CommentContentService.class);
    private final UserRepository userRepository = mock(UserRepository.class);

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        given(userRepository.findById(AUTHOR_ID)).willReturn(Optional.of(author));
        mvc = MockMvcBuilders.standaloneSetup(new CommentContentController(commentContentService, userRepository))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void returns201WhenCommentIsCreated() throws Exception {
        CommentCreateResponse response = new CommentCreateResponse(
                "101", "42", "7", "댓글", "작성자", OffsetDateTime.parse("2026-11-27T11:00:00Z")
        );
        given(commentContentService.createComment(POST_ID, author, new CommentCreateRequest("댓글")))
                .willReturn(response);

        mvc.perform(post(COMMENT_PATH, POST_ID)
                        .principal(() -> Long.toString(AUTHOR_ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"댓글\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void returns400WhenCommentInputIsInvalid() throws Exception {
        given(commentContentService.createComment(POST_ID, author, new CommentCreateRequest("")))
                .willThrow(new InvalidInputException());

        mvc.perform(post(COMMENT_PATH, POST_ID)
                        .principal(() -> Long.toString(AUTHOR_ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void returns404WhenPostDoesNotExist() throws Exception {
        given(commentContentService.createComment(POST_ID, author, new CommentCreateRequest("댓글")))
                .willThrow(new PostException(PostErrorCode.POST_NOT_FOUND));

        mvc.perform(post(COMMENT_PATH, POST_ID)
                        .principal(() -> Long.toString(AUTHOR_ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"댓글\"}"))
                .andExpect(status().isNotFound());
    }
}
