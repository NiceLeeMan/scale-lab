package io.github.niceleeman.scalelab.auth.infra.jwt;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class JwtAuthenticationFilterTest {

    private final JwtTokenProvider jwtTokenProvider = mock(JwtTokenProvider.class);
    private final JwtAuthenticationEntryPoint entryPoint = mock(JwtAuthenticationEntryPoint.class);
    private final FilterChain filterChain = mock(FilterChain.class);
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private final JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtTokenProvider, entryPoint);

    @BeforeEach
    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("토큰이 없으면 검증하지 않고 다음 필터로 넘긴다")
    void continuesWithoutToken() throws Exception {
        filter.doFilter(request, response, filterChain);

        verifyNoInteractions(jwtTokenProvider, entryPoint);
        verify(filterChain).doFilter(request, response);
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    @DisplayName("검증된 사용자 ID로 인증 정보를 등록하고 다음 필터로 넘긴다")
    void registersAuthenticationForValidToken() throws Exception {
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer access-token");
        given(jwtTokenProvider.validateToken("access-token")).willReturn(7L);

        filter.doFilter(request, response, filterChain);

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        assertNotNull(authentication);
        assertTrue(authentication.isAuthenticated());
        assertEquals("7", authentication.getName());
        verify(filterChain).doFilter(request, response);
        verifyNoInteractions(entryPoint);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Basic token", "Bearer", "Bearer "})
    @DisplayName("헤더 형식이 잘못되면 인증 정보를 비우고 실패 처리기를 호출한다")
    void rejectsMalformedHeader(String header) throws Exception {
        request.addHeader(HttpHeaders.AUTHORIZATION, header);
        setPreviousAuthentication();

        filter.doFilter(request, response, filterChain);

        verifyNoInteractions(jwtTokenProvider);
        assertAuthenticationFailure();
    }

    @Test
    @DisplayName("토큰 검증에 실패하면 인증 정보를 비우고 실패 처리기를 호출한다")
    void handlesTokenValidationFailure() throws Exception {
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer invalid-token");
        given(jwtTokenProvider.validateToken("invalid-token"))
                .willThrow(new BadCredentialsException("유효하지 않은 토큰"));
        setPreviousAuthentication();

        filter.doFilter(request, response, filterChain);

        assertAuthenticationFailure();
    }

    private void setPreviousAuthentication() {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("previous-user", null, List.of())
        );
    }

    private void assertAuthenticationFailure() throws Exception {
        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(entryPoint).commence(eq(request), eq(response), isA(AuthenticationException.class));
        verifyNoInteractions(filterChain);
    }
}
