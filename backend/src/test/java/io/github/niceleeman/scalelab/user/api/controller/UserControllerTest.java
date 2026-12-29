package io.github.niceleeman.scalelab.user.api.controller;

import io.github.niceleeman.scalelab.global.exception.GlobalExceptionHandler;
import io.github.niceleeman.scalelab.global.exception.RequestAuthenticationException;
import io.github.niceleeman.scalelab.user.application.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class UserControllerTest {

    private final UserService userService = mock(UserService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new UserController(userService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("로그인한 본인의 탈퇴를 요청하면 본문 없는 204를 반환한다")
    void returns204WhenUserWithdraws() throws Exception {
        mvc.perform(delete("/api/users/me").principal(() -> "7"))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(userService).withdraw(7L);
    }

    @Test
    @DisplayName("인증 정보가 없는 탈퇴 요청은 기존 인증 오류 형식으로 401을 반환한다")
    void returns401WithoutPrincipal() throws Exception {
        mvc.perform(delete("/api/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                .andExpect(jsonPath("$.code").value("AUTH_REQUIRED"));

        verifyNoInteractions(userService);
    }

    @Test
    @DisplayName("이미 삭제된 회원의 탈퇴 요청은 401을 반환한다")
    void returns401ForDeletedUser() throws Exception {
        doThrow(RequestAuthenticationException.required()).when(userService).withdraw(7L);

        mvc.perform(delete("/api/users/me").principal(() -> "7"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                .andExpect(jsonPath("$.code").value("AUTH_REQUIRED"));
    }
}
