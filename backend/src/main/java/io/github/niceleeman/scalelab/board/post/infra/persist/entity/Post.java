package io.github.niceleeman.scalelab.board.post.infra.persist.entity;


import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import java.time.OffsetDateTime;


@Entity
@Table(name = "posts")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Post {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "post_id")
    private Long postId;

    @NotNull
    @Column(name = "user_id", nullable = false)
    private Long userId;

    @NotNull
    @Column(name = "nickname", nullable = false, columnDefinition = "TEXT")
    private String nickname;

    @NotBlank
    @Size(min = 1, max = 100)
    @Column(name = "title", nullable = false, columnDefinition = "TEXT")
    private String title;

    @NotBlank
    @Size(min = 1, max = 500)
    @Column(name = "content", nullable = false, columnDefinition = "TEXT")
    private String content;

    @Generated(event = EventType.INSERT)
    @Column(
            name = "created_at",
            nullable = false,
            insertable = false,
            updatable = false,
            columnDefinition = "TIMESTAMPTZ"
    )
    private OffsetDateTime createdAt;

    @PositiveOrZero
    @Column(name = "view_count", nullable = false)
    private long viewCount = 0L;

    @PositiveOrZero
    @Column(name = "like_count", nullable = false)
    private long likeCount = 0L;

    @PositiveOrZero
    @Column(name = "comment_count", nullable = false)
    private long commentCount = 0L;

    public Post(Long userId, String nickname, String title, String content) {
        this.userId = userId;
        this.nickname = nickname;
        this.title = title;
        this.content = content;
    }
}