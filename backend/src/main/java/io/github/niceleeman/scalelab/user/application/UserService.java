package io.github.niceleeman.scalelab.user.application;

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

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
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
}
