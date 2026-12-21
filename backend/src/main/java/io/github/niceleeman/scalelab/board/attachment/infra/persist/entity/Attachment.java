package io.github.niceleeman.scalelab.board.attachment.infra.persist.entity;


import io.github.niceleeman.scalelab.board.attachment.domain.FileType;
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
        name = "files",
        indexes = {
                @Index(name = "idx_files_post", columnList = "post_id"),
                @Index(name = "idx_files_user", columnList = "user_id")
        }
)
@Getter
public class Attachment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "file_id")
    private Long fileId;

    @NotNull
    @Column(
            name = "upload_request_id",
            nullable = false,
            unique = true
    )
    private Long uploadRequestId;

    @NotNull
    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "post_id")
    private Long postId;

    @NotNull
    @Column(
            name = "original_filename",
            nullable = false,
            columnDefinition = "TEXT"
    )
    private String originalFilename;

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
    @Column(name = "file_type", nullable = false, length = 10)
    private FileType fileType;

    @NotNull
    @Column(
            name = "content_type",
            nullable = false,
            columnDefinition = "TEXT"
    )
    private String contentType;

    @NotNull
    @Positive
    @Column(name = "size_bytes", nullable = false)
    private Long sizeBytes;

    @Generated(event = EventType.INSERT)
    @ColumnDefault("CURRENT_TIMESTAMP")
    @Column(
            name = "uploaded_at",
            nullable = false,
            insertable = false,
            updatable = false,
            columnDefinition = "TIMESTAMPTZ"
    )
    private OffsetDateTime uploadedAt;

    protected Attachment() {
    }

    public Attachment(
            Long uploadRequestId,
            Long userId,
            String originalFilename,
            String storageKey,
            FileType fileType,
            String contentType,
            Long sizeBytes
    ) {
        this.uploadRequestId = uploadRequestId;
        this.userId = userId;
        this.originalFilename = originalFilename;
        this.storageKey = storageKey;
        this.fileType = fileType;
        this.contentType = contentType;
        this.sizeBytes = sizeBytes;
    }

    public void attachToPost(Long postId) {
        if (this.postId != null) {
            throw new IllegalStateException(
                    "이미 다른 게시글에 연결된 첨부파일입니다."
            );
        }

        this.postId = postId;
    }

}
