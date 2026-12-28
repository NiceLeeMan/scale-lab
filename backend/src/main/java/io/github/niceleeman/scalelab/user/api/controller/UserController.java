package io.github.niceleeman.scalelab.user.api.controller;

import io.github.niceleeman.scalelab.global.exception.InvalidInputException;
import io.github.niceleeman.scalelab.user.api.dto.UserSignupRequest;
import io.github.niceleeman.scalelab.user.api.dto.UserSignupResponse;
import io.github.niceleeman.scalelab.user.application.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping("/signup")
    public ResponseEntity<UserSignupResponse> signup(
            @Valid @RequestBody UserSignupRequest request
    ) {
        Long userId = userService.signup(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(new UserSignupResponse(userId));
    }
}
