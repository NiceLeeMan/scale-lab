package io.github.niceleeman.scalelab.board.post.infra.persist.entity;


import jakarta.persistence.*;

@Entity
@Table(name = "post_likes",
        uniqueConstraints = {
                @UniqueConstraint(columnNames = {"post_id", "user_id"})
        },
        indexes = {
                @Index(name = "idx_post_likes_user", columnList = "user_id")
        }
)
public class PostLike {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "like_id")
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;


    @Column(name = "post_id", nullable = false)
    private Long postId;
}
