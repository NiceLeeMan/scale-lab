package io.github.niceleeman.scalelab.user.application;

import io.github.niceleeman.scalelab.board.attachment.infra.persist.repository.AttachmentRepository;
import io.github.niceleeman.scalelab.board.attachment.infra.persist.repository.UploadRequestRepository;
import io.github.niceleeman.scalelab.board.comment.infra.persist.repository.CommentRepository;
import io.github.niceleeman.scalelab.board.post.infra.persist.repository.PostContentRepository;
import io.github.niceleeman.scalelab.board.post.infra.persist.repository.PostLikeRepository;
import io.github.niceleeman.scalelab.global.exception.RequestAuthenticationException;
import io.github.niceleeman.scalelab.user.api.dto.UserSignupRequest;
import io.github.niceleeman.scalelab.user.domain.UserErrorCode;
import io.github.niceleeman.scalelab.user.domain.UserException;
import io.github.niceleeman.scalelab.user.infra.persist.entity.User;
import io.github.niceleeman.scalelab.user.infra.persist.repository.UserRepository;
import jakarta.transaction.Transactional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final PostContentRepository postContentRepository;
    private final CommentRepository commentRepository;
    private final PostLikeRepository postLikeRepository;
    private final AttachmentRepository attachmentRepository;
    private final UploadRequestRepository uploadRequestRepository;

    public UserService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       PostContentRepository postContentRepository,
                       CommentRepository commentRepository,
                       PostLikeRepository postLikeRepository,
                       AttachmentRepository attachmentRepository,
                       UploadRequestRepository uploadRequestRepository) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.postContentRepository = postContentRepository;
        this.commentRepository = commentRepository;
        this.postLikeRepository = postLikeRepository;
        this.attachmentRepository = attachmentRepository;
        this.uploadRequestRepository = uploadRequestRepository;
    }

    @Transactional
    public Long signup(UserSignupRequest request) {
        String email = request.email();
        if (userRepository.existsByEmail(email)) {
            throw new UserException(UserErrorCode.EMAIL_ALREADY_REGISTERED);
        }

        String nickname = request.nickname();
        if (userRepository.existsByNickname(nickname)) {
            throw new UserException(UserErrorCode.NICKNAME_ALREADY_REGISTERED);
        }

        String passwordHash = passwordEncoder.encode(request.password());
        User user = new User(nickname, email, passwordHash);
        return userRepository.save(user).getUserId();
    }

    @Transactional
    public void withdraw(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(RequestAuthenticationException::required);

        postContentRepository.detachUser(userId);
        commentRepository.detachUser(userId);
        postLikeRepository.detachUser(userId);
        attachmentRepository.detachUser(userId);
        uploadRequestRepository.detachUser(userId);

        userRepository.delete(user);
    }
}
