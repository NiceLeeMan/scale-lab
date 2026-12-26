package io.github.niceleeman.scalelab.global.exception;

import jakarta.servlet.ServletException;
import jakarta.validation.constraints.Positive;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GlobalExceptionHandlerTest {

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new TestController())
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();

    @Test
    void usesBusinessErrorCodeStatusAndMessage() throws Exception {
        mvc.perform(get("/test/business"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TEST_FAILURE"))
                .andExpect(jsonPath("$.message").value("Test failure"))
                .andExpect(jsonPath("$.details").doesNotHaveJsonPath());
    }

    @ParameterizedTest
    @ValueSource(strings = {"invalid", "0"})
    void returnsInvalidInputForRequestArgumentErrors(String id) throws Exception {
        mvc.perform(get("/test/id/{id}", id))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.message").value("요청 인자가 올바르지 않습니다."));
    }

    @Test
    void leavesOtherRuntimeExceptionsToSpring() {
        ServletException exception = assertThrows(ServletException.class,
                () -> mvc.perform(get("/test/legacy")));

        assertInstanceOf(IllegalArgumentException.class, exception.getCause());
    }

    private enum TestErrorCode implements ErrorCode {
        TEST_FAILURE;

        @Override
        public HttpStatus status() {
            return HttpStatus.CONFLICT;
        }

        @Override
        public String code() {
            return name();
        }

        @Override
        public String defaultMessage() {
            return "Test failure";
        }
    }

    private static final class TestBusinessException extends BusinessException {

        private TestBusinessException() {
            super(TestErrorCode.TEST_FAILURE);
        }
    }

    @RestController
    class TestController {

        @GetMapping("/test/business")
        void failWithBusinessException() {
            throw new TestBusinessException();
        }

        @GetMapping("/test/id/{id}")
        long readId(@PathVariable("id") @Positive long id) {
            return id;
        }

        @GetMapping("/test/legacy")
        void failWithIllegalArgumentException() {
            throw new IllegalArgumentException("Legacy failure");
        }
    }
}
