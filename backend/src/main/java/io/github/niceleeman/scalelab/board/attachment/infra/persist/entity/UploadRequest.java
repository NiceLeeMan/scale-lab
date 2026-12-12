package io.github.niceleeman.scalelab.board.attachment.infra.persist.entity;

import io.github.niceleeman.scalelab.board.attachment.domain.UploadRequestStatus;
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

    @NotNull
    @Column(name = "user_id", nullable = false)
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
}