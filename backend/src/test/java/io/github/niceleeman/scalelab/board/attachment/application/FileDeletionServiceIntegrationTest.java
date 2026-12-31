package io.github.niceleeman.scalelab.board.attachment.application;

import io.github.niceleeman.scalelab.board.attachment.domain.FileDeletionReason;
import io.github.niceleeman.scalelab.board.attachment.domain.FileDeletionTaskStatus;
import io.github.niceleeman.scalelab.board.attachment.infra.persist.entity.FileDeletionTask;
import io.github.niceleeman.scalelab.board.attachment.infra.persist.repository.FileDeletionTaskRepository;
import io.github.niceleeman.scalelab.board.attachment.infra.storage.S3StorageClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import software.amazon.awssdk.awscore.exception.AwsErrorDetails;
import software.amazon.awssdk.core.exception.ApiCallTimeoutException;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectsRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectsResponse;
import software.amazon.awssdk.services.s3.model.DeletedObject;
import software.amazon.awssdk.services.s3.model.ObjectIdentifier;
import software.amazon.awssdk.services.s3.model.S3Error;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@SpringBootTest(
        classes = {
                FileDeletionService.class, FileDeletionTaskWriter.class, S3StorageClient.class,
                FileDeletionServiceIntegrationTest.TestApplication.class
        },
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {
                "spring.jpa.hibernate.ddl-auto=create-drop",
                "spring.jpa.properties.hibernate.hbm2ddl.create_namespaces=true",
                "storage.s3.bucket=file-deletion-test"
        }
)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@MockitoBean(types = S3Presigner.class)
class FileDeletionServiceIntegrationTest {

    private static final String TEST_SCHEMA = "file_deletion_test_" + UUID.randomUUID().toString().replace("-", "");

    @TestConfiguration(proxyBeanMethods = false)
    @EnableAutoConfiguration
    @EntityScan(basePackageClasses = FileDeletionTask.class)
    @EnableJpaRepositories(basePackageClasses = FileDeletionTaskRepository.class)
    static class TestApplication {
    }

    @Autowired
    private FileDeletionService fileDeletionService;

    @Autowired
    private FileDeletionTaskRepository fileDeletionTaskRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoBean
    private S3Client s3Client;

    @DynamicPropertySource
    static void useIsolatedSchema(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.hikari.schema", () -> TEST_SCHEMA);
        registry.add("spring.jpa.properties.hibernate.default_schema", () -> TEST_SCHEMA);
    }

    @BeforeEach
    void clearTasks() {
        jdbcTemplate.update("DELETE FROM file_deletion_tasks");
    }

    @Test
    @DisplayName("정상 삭제와 이미 없는 원본의 성공 응답을 받으면 작업을 완료로 기록한다")
    void completesDeletedAndAlreadyMissingObjects() {
        String existingKey = "uploads/existing";
        String missingKey = "uploads/already-missing";
        long existingTaskId = insertPendingTask(existingKey);
        long missingTaskId = insertPendingTask(missingKey);
        // S3는 원본이 이미 없어도 Deleted 목록으로 응답한다.
        when(s3Client.deleteObjects(any(DeleteObjectsRequest.class)))
                .thenReturn(successResponse(List.of(existingKey, missingKey)));

        fileDeletionService.deletePendingFiles();

        assertCompleted(findTask(existingTaskId));
        assertCompleted(findTask(missingTaskId));
        assertEquals(FileDeletionReason.POST_DELETED, findTask(existingTaskId).getReason());
        verifySingleDeleteRequest(List.of(existingKey, missingKey));
    }

    @Test
    @DisplayName("일부 키만 실패하면 해당 작업에만 실패 원인을 기록하고 NoSuchKey는 완료로 처리한다")
    void recordsOnlyIndividualFailuresAndCompletesNoSuchKey() {
        String deletedKey = "uploads/deleted";
        String deniedKey = "uploads/access-denied";
        String missingKey = "uploads/no-such-key";
        long deletedTaskId = insertPendingTask(deletedKey);
        long deniedTaskId = insertPendingTask(deniedKey);
        long missingTaskId = insertPendingTask(missingKey);
        when(s3Client.deleteObjects(any(DeleteObjectsRequest.class)))
                .thenReturn(DeleteObjectsResponse.builder()
                        .deleted(DeletedObject.builder().key(deletedKey).build())
                        .errors(
                                S3Error.builder().key(deniedKey).code("AccessDenied")
                                        .message("Access Denied (request details)").build(),
                                S3Error.builder().key(missingKey).code("NoSuchKey")
                                        .message("The specified key does not exist.").build()
                        )
                        .build());

        fileDeletionService.deletePendingFiles();

        assertCompleted(findTask(deletedTaskId));
        assertCompleted(findTask(missingTaskId));
        assertFailed(findTask(deniedTaskId), "AccessDenied: S3 객체 삭제 권한이 없습니다.");
        assertEquals(FileDeletionReason.POST_DELETED, findTask(deniedTaskId).getReason());
        verifySingleDeleteRequest(List.of(deletedKey, deniedKey, missingKey));
    }

    @Test
    @DisplayName("S3가 요청 전체를 서비스 오류로 거절하면 청크 전체를 실패로 기록한다")
    void failsEntireChunkWhenS3RejectsRequest() {
        String firstKey = "uploads/service-error-first";
        String secondKey = "uploads/service-error-second";
        long firstTaskId = insertPendingTask(firstKey);
        long secondTaskId = insertPendingTask(secondKey);
        when(s3Client.deleteObjects(any(DeleteObjectsRequest.class)))
                .thenThrow(S3Exception.builder()
                        .statusCode(503)
                        .awsErrorDetails(AwsErrorDetails.builder()
                                .errorCode("ServiceUnavailable")
                                .errorMessage("Service is unable to handle request.")
                                .build())
                        .build());

        assertDoesNotThrow(fileDeletionService::deletePendingFiles);

        assertFailed(findTask(firstTaskId), "ServiceUnavailable: S3 서비스 오류로 삭제에 실패했습니다.");
        assertFailed(findTask(secondTaskId), "ServiceUnavailable: S3 서비스 오류로 삭제에 실패했습니다.");
        verifySingleDeleteRequest(List.of(firstKey, secondKey));
    }

    @Test
    @DisplayName("요청이 타임아웃되면 개별 삭제 여부를 추정하지 않고 청크 전체를 실패로 기록한다")
    void failsEntireChunkWhenRequestTimesOut() {
        String firstKey = "uploads/timeout-first";
        String secondKey = "uploads/timeout-second";
        long firstTaskId = insertPendingTask(firstKey);
        long secondTaskId = insertPendingTask(secondKey);
        when(s3Client.deleteObjects(any(DeleteObjectsRequest.class)))
                .thenThrow(ApiCallTimeoutException.create(180_000));

        assertDoesNotThrow(fileDeletionService::deletePendingFiles);

        assertFailed(findTask(firstTaskId), "TIMEOUT: S3 응답 대기 시간을 초과했습니다.");
        assertFailed(findTask(secondTaskId), "TIMEOUT: S3 응답 대기 시간을 초과했습니다.");
        verifySingleDeleteRequest(List.of(firstKey, secondKey));
    }

    @Test
    @DisplayName("사유와 관계없이 실행 시각이 된 PENDING 중 오래된 1000개만 한 번 처리한다")
    void processesOnlyOneChunkOfDuePendingTasksRegardlessOfReason() {
        OffsetDateTime past = OffsetDateTime.now().minusDays(1);
        FileDeletionReason[] reasons = FileDeletionReason.values();
        List<Object[]> rows = new ArrayList<>();
        List<String> expectedKeys = new ArrayList<>();
        Map<String, FileDeletionReason> expectedReasons = new HashMap<>();
        for (int index = 0; index < 1_001; index++) {
            String key = "uploads/chunk-" + index;
            FileDeletionReason reason = reasons[index % reasons.length];
            rows.add(new Object[]{key, reason.name(), past.plusSeconds(index), past});
            if (index < 1_000) {
                expectedKeys.add(key);
                expectedReasons.put(key, reason);
            }
        }
        jdbcTemplate.batchUpdate("""
                INSERT INTO file_deletion_tasks (storage_key, reason, requested_at, next_attempt_at)
                VALUES (?, ?, ?, ?)
                """, rows);

        // 더 오래된 작업이어도 실행 시각이 미래이거나 PENDING이 아니면 처리하지 않는다.
        insertTask("uploads/future", FileDeletionReason.POST_DELETED, FileDeletionTaskStatus.PENDING,
                past.minusDays(1), OffsetDateTime.now().plusDays(1));
        for (FileDeletionTaskStatus status : List.of(
                FileDeletionTaskStatus.PROCESSING, FileDeletionTaskStatus.COMPLETED, FileDeletionTaskStatus.FAILED)) {
            insertTask("uploads/" + status, FileDeletionReason.POST_DELETED, status, past.minusDays(1), past);
        }
        List<String> skippedKeys = List.of("uploads/chunk-1000", "uploads/future", "uploads/PROCESSING",
                "uploads/COMPLETED", "uploads/FAILED");
        Map<String, Map<String, Object>> skippedBefore = new HashMap<>();
        for (String key : skippedKeys) {
            skippedBefore.put(key, taskSnapshot(key));
        }
        when(s3Client.deleteObjects(any(DeleteObjectsRequest.class))).thenAnswer(invocation -> {
            DeleteObjectsRequest request = invocation.getArgument(0);
            return successResponse(request.delete().objects().stream().map(ObjectIdentifier::key).toList());
        });

        fileDeletionService.deletePendingFiles();

        verifySingleDeleteRequest(expectedKeys);
        List<FileDeletionTask> processed = fileDeletionTaskRepository.findAll().stream()
                .filter(task -> expectedReasons.containsKey(task.getStorageKey()))
                .toList();
        assertEquals(1_000, processed.size());
        for (FileDeletionTask task : processed) {
            assertCompleted(task);
            assertEquals(expectedReasons.get(task.getStorageKey()), task.getReason());
        }
        for (String key : skippedKeys) {
            assertEquals(skippedBefore.get(key), taskSnapshot(key), key);
        }
    }

    @Test
    @DisplayName("실행 가능한 작업이 없으면 S3를 호출하지 않고 기존 작업을 유지한다")
    void skipsS3WhenNoPendingTaskIsDue() {
        OffsetDateTime past = OffsetDateTime.now().minusDays(1);
        String key = "uploads/not-due";
        insertTask(key, FileDeletionReason.ATTACHMENT_REMOVED, FileDeletionTaskStatus.PENDING,
                past, OffsetDateTime.now().plusDays(1));
        Map<String, Object> before = taskSnapshot(key);

        fileDeletionService.deletePendingFiles();

        verifyNoInteractions(s3Client);
        assertEquals(before, taskSnapshot(key));
    }

    private long insertPendingTask(String storageKey) {
        OffsetDateTime past = OffsetDateTime.now().minusHours(1);
        return insertTask(storageKey, FileDeletionReason.POST_DELETED, FileDeletionTaskStatus.PENDING, past, past);
    }

    private long insertTask(String storageKey, FileDeletionReason reason, FileDeletionTaskStatus status,
                            OffsetDateTime requestedAt, OffsetDateTime nextAttemptAt) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO file_deletion_tasks (storage_key, reason, status, requested_at, next_attempt_at)
                VALUES (?, ?, ?, ?, ?)
                RETURNING task_id
                """, Long.class, storageKey, reason.name(), status.name(), requestedAt, nextAttemptAt);
    }

    private FileDeletionTask findTask(long taskId) {
        return fileDeletionTaskRepository.findById(taskId).orElseThrow();
    }

    private Map<String, Object> taskSnapshot(String storageKey) {
        return jdbcTemplate.queryForMap("SELECT * FROM file_deletion_tasks WHERE storage_key = ?", storageKey);
    }

    private DeleteObjectsResponse successResponse(List<String> storageKeys) {
        return DeleteObjectsResponse.builder()
                .deleted(storageKeys.stream().map(key -> DeletedObject.builder().key(key).build()).toList())
                .build();
    }

    private void verifySingleDeleteRequest(List<String> expectedKeys) {
        ArgumentCaptor<DeleteObjectsRequest> captor = ArgumentCaptor.forClass(DeleteObjectsRequest.class);
        verify(s3Client).deleteObjects(captor.capture());
        verifyNoMoreInteractions(s3Client);
        DeleteObjectsRequest request = captor.getValue();
        assertEquals("file-deletion-test", request.bucket());
        assertEquals(expectedKeys, request.delete().objects().stream().map(ObjectIdentifier::key).toList());
        assertEquals(Boolean.FALSE, request.delete().quiet());
    }

    private void assertCompleted(FileDeletionTask task) {
        assertEquals(FileDeletionTaskStatus.COMPLETED, task.getStatus());
        assertEquals(1, task.getAttemptCount());
        assertNotNull(task.getProcessingStartedAt());
        assertNotNull(task.getCompletedAt());
        assertFalse(task.getCompletedAt().isBefore(task.getProcessingStartedAt()));
        assertNull(task.getLastError());
    }

    private void assertFailed(FileDeletionTask task, String expectedError) {
        assertEquals(FileDeletionTaskStatus.FAILED, task.getStatus());
        assertEquals(1, task.getAttemptCount());
        assertNotNull(task.getProcessingStartedAt());
        assertNull(task.getCompletedAt());
        assertEquals(expectedError, task.getLastError());
    }
}
