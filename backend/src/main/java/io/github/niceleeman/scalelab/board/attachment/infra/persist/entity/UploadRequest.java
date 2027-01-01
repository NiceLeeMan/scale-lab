package io.github.niceleeman.scalelab.board.attachment.infra.persist.entity;

import io.github.niceleeman.scalelab.board.attachment.domain.UploadRequestStatus;
import io.github.niceleeman.scalelab.board.attachment.domain.AttachmentErrorCode;
import io.github.niceleeman.scalelab.board.attachment.domain.AttachmentException;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import java.time.OffsetDateTime;

@Entity
@Table(
        name = "upload_requests",
        indexes = {
                @Index(
                        name = "idx_upload_requests_user",
                        columnList = "user_id"
                )
        }
)
@Getter
public class UploadRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "upload_request_id")
    private Long uploadRequestId;

    @Column(name = "user_id")
    private Long userId;

    @NotNull
    @Column(
            name = "original_filename",
            nullable = false,
            columnDefinition = "TEXT"
    )
    private String originalFilename;

    @NotNull
    @Positive
    @Column(name = "declared_size_bytes", nullable = false)
    private Long declaredSizeBytes;

    @NotNull
    @Column(
            name = "declared_content_type",
            nullable = false,
            columnDefinition = "TEXT"
    )
    private String declaredContentType;

    @NotNull
    @Column(
            name = "storage_key",
            nullable = false,
            unique = true,
            columnDefinition = "TEXT"
    )
    private String storageKey;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    @ColumnDefault("'PREPARED'")
    private UploadRequestStatus status = UploadRequestStatus.PREPARED;

    @Generated(event = EventType.INSERT)
    @ColumnDefault("CURRENT_TIMESTAMP")
    @Column(
            name = "prepared_at",
            nullable = false,
            insertable = false,
            updatable = false,
            columnDefinition = "TIMESTAMPTZ"
    )
    private OffsetDateTime preparedAt;

    @NotNull
    @Column(
            name = "upload_expires_at",
            nullable = false,
            columnDefinition = "TIMESTAMPTZ"
    )
    private OffsetDateTime uploadExpiresAt;

    @NotNull
    @Column(
            name = "complete_before",
            nullable = false,
            columnDefinition = "TIMESTAMPTZ"
    )
    private OffsetDateTime completeBefore;

    @Column(
            name = "verification_started_at",
            columnDefinition = "TIMESTAMPTZ"
    )
    private OffsetDateTime verificationStartedAt;

    protected UploadRequest() {
    }

    public UploadRequest(
            Long userId,
            String originalFilename,
            Long declaredSizeBytes,
            String declaredContentType,
            String storageKey,
            OffsetDateTime uploadExpiresAt,
            OffsetDateTime completeBefore
    ) {
        this.userId = userId;
        this.originalFilename = originalFilename;
        this.declaredSizeBytes = declaredSizeBytes;
        this.declaredContentType = declaredContentType;
        this.storageKey = storageKey;
        this.uploadExpiresAt = uploadExpiresAt;
        this.completeBefore = completeBefore;
    }

    public void markCompleted() {
        this.status = UploadRequestStatus.COMPLETED;
    }

    public void validateForCompletion(Long userId, OffsetDateTime now) {
        if (this.userId == null || !this.userId.equals(userId)) {
            throw new IllegalArgumentException("업로드 요청의 소유자가 아닙니다.");
        }

        switch (this.status) {
            case VERIFYING ->
                    throw new IllegalArgumentException("이미 업로드 완료 확인이 진행 중입니다.");

            case UNUSABLE ->
                    throw new AttachmentException(AttachmentErrorCode.UPLOAD_REQUEST_NOT_COMPLETABLE);

            case COMPLETED -> {
                return;
            }

            case PREPARED -> {
                if (!now.isBefore(this.completeBefore)) {
                    throw new AttachmentException(AttachmentErrorCode.UPLOAD_REQUEST_NOT_COMPLETABLE);
                }
            }
        }
    }


}
