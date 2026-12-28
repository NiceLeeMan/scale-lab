package io.github.niceleeman.scalelab.user.infra.persist.entity;


import io.github.niceleeman.scalelab.user.domain.UserStatus;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;
import java.time.OffsetDateTime;
import java.util.Objects;


@Entity
@Table(name = "users")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "user_id")
    private Long userId;

    @NotBlank
    @Column(
            name = "nickname",
            unique = true,
            nullable = false,
            columnDefinition = "TEXT"
    )
    private String nickname;

    @Column(name = "email", unique = true, length = 254)
    private String email;

    @Column(name = "password_hash", columnDefinition = "TEXT")
    private String passwordHash;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private UserStatus status = UserStatus.ACTIVE;

    @Generated(event = EventType.INSERT)
    @Column(name = "created_at",
            nullable = false,
            insertable = false,
            updatable = false,
            columnDefinition = "TIMESTAMPTZ"
    )
    private OffsetDateTime created_at;

    @Column(name = "withdrawn_at", columnDefinition = "TIMESTAMPTZ")
    private OffsetDateTime withdrawnAt;


    public User(String nickname) {
        this.nickname = nickname;
    }

    public User(String nickname, String email, String passwordHash) {
        this(nickname);
        this.email = Objects.requireNonNull(email, "email");
        this.passwordHash = Objects.requireNonNull(passwordHash, "passwordHash");
    }

}
