package io.github.niceleeman.scalelab.user.application;

import io.github.niceleeman.scalelab.auth.api.dto.LoginRequest;
import io.github.niceleeman.scalelab.auth.application.AuthService;
import io.github.niceleeman.scalelab.auth.infra.jwt.JwtTokenProvider;
import io.github.niceleeman.scalelab.user.domain.UserErrorCode;
import io.github.niceleeman.scalelab.user.domain.UserException;
import io.github.niceleeman.scalelab.user.infra.persist.entity.User;
import io.github.niceleeman.scalelab.user.infra.persist.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verifyNoInteractions;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.hbm2ddl.create_namespaces=true"
})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@MockitoBean(types = {S3Client.class, S3Presigner.class, JwtTokenProvider.class})
class UserWithdrawalIntegrationTest {

    private static final String TEST_SCHEMA = "user_withdrawal_test_" + UUID.randomUUID().toString().replace("-", "");
    private static final List<String> ACTIVITY_TABLES = List.of(
            "posts", "comments", "post_likes", "files", "upload_requests"
    );
    private static final String PASSWORD = "ValidPassword123";

    @Autowired
    private UserService userService;

    @Autowired
    private AuthService authService;

    @MockitoSpyBean
    private UserRepository userRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private S3Client s3Client;

    @DynamicPropertySource
    static void useIsolatedSchema(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.hikari.schema", () -> TEST_SCHEMA);
        registry.add("spring.jpa.properties.hibernate.default_schema", () -> TEST_SCHEMA);
    }

    @Test
    @DisplayName("활동이 없는 회원을 물리 삭제하고 기존 이메일과 비밀번호의 로그인을 거절한다")
    void deletesUserWithoutActivityAndRejectsLogin() {
        Long userId = createUser();
        String email = userRepository.findById(userId).orElseThrow().getEmail();

        userService.withdraw(userId);

        assertFalse(userRepository.existsById(userId));
        assertTrue(userRepository.findByEmail(email).isEmpty());
        UserException exception = assertThrows(UserException.class,
                () -> authService.login(new LoginRequest(email, PASSWORD)));
        assertEquals(UserErrorCode.INVALID_CREDENTIALS, exception.getErrorCode());
    }

    @Test
    @DisplayName("탈퇴자의 회원 연결만 해제하고 활동·닉네임·집계·첨부와 다른 회원의 연결을 유지한다")
    void detachesUserAndPreservesAllActivityData() {
        Long userId = createUserWithActivity();
        Map<String, List<Map<String, Object>>> expected = activitySnapshot();
        expected.values().forEach(rows -> rows.forEach(row -> {
            if (userId.equals(row.get("user_id"))) {
                row.put("user_id", null);
            }
        }));

        userService.withdraw(userId);

        assertFalse(userRepository.existsById(userId));
        assertEquals(expected, activitySnapshot());
        verifyNoInteractions(s3Client);
    }

    @Test
    @DisplayName("회원 삭제에 실패하면 앞서 해제한 모든 회원 연결이 롤백된다")
    void rollsBackAllDetachmentsWhenUserDeletionFails() {
        Long userId = createUserWithActivity();
        Map<String, List<Map<String, Object>>> before = activitySnapshot();
        doThrow(new DataIntegrityViolationException("회원 삭제 실패"))
                .when(userRepository).delete(any(User.class));

        assertThrows(DataIntegrityViolationException.class, () -> userService.withdraw(userId));

        assertTrue(userRepository.existsById(userId));
        assertEquals(before, activitySnapshot());
    }

    private Long createUser() {
        String identifier = UUID.randomUUID().toString();
        return jdbcTemplate.queryForObject("""
                INSERT INTO users (nickname, email, password_hash, status, created_at)
                VALUES (?, ?, ?, 'ACTIVE', CURRENT_TIMESTAMP)
                RETURNING user_id
                """, Long.class, identifier, identifier + "@example.com", passwordEncoder.encode(PASSWORD));
    }

    private Long createUserWithActivity() {
        Long userId = createUser();
        Long otherUserId = createUser();
        Long postId = createPost(userId);
        Long otherPostId = createPost(otherUserId);
        jdbcTemplate.update("""
                INSERT INTO comments (post_id, user_id, nickname, content)
                VALUES (?, ?, '작성 당시 닉네임', '본인의 댓글'),
                       (?, ?, '다른 회원 닉네임', '다른 회원의 댓글')
                """, postId, userId, postId, otherUserId);
        jdbcTemplate.update("""
                INSERT INTO post_likes (post_id, user_id) VALUES (?, ?), (?, ?)
                """, otherPostId, userId, postId, otherUserId);
        jdbcTemplate.update("UPDATE posts SET like_count = 1, comment_count = 2 WHERE post_id = ?", postId);
        jdbcTemplate.update("UPDATE posts SET like_count = 1 WHERE post_id = ?", otherPostId);

        String storageKey = "uploads/" + UUID.randomUUID();
        Long uploadRequestId = createUploadRequest(userId, storageKey, "COMPLETED");
        jdbcTemplate.update("""
                INSERT INTO files (upload_request_id, user_id, post_id, original_filename,
                                   storage_key, file_type, content_type, size_bytes)
                VALUES (?, ?, ?, 'image.png', ?, 'IMAGE', 'image/png', 100)
                """, uploadRequestId, userId, postId, storageKey);
        createUploadRequest(userId, "uploads/" + UUID.randomUUID(), "PREPARED");
        return userId;
    }

    private Long createPost(Long userId) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO posts (user_id, nickname, title, content, view_count, like_count, comment_count)
                VALUES (?, '작성 당시 닉네임', '제목', '본문', 4, 0, 0)
                RETURNING post_id
                """, Long.class, userId);
    }

    private Long createUploadRequest(Long userId, String storageKey, String status) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO upload_requests (user_id, original_filename, declared_size_bytes,
                                             declared_content_type, storage_key, status,
                                             upload_expires_at, complete_before)
                VALUES (?, 'image.png', 100, 'image/png', ?, ?,
                        CURRENT_TIMESTAMP + INTERVAL '10 minutes', CURRENT_TIMESTAMP + INTERVAL '15 minutes')
                RETURNING upload_request_id
                """, Long.class, userId, storageKey, status);
    }

    private Map<String, List<Map<String, Object>>> activitySnapshot() {
        Map<String, List<Map<String, Object>>> snapshot = new LinkedHashMap<>();
        for (String table : ACTIVITY_TABLES) {
            snapshot.put(table, jdbcTemplate.queryForList("SELECT * FROM " + table + " ORDER BY 1"));
        }
        return snapshot;
    }
}
