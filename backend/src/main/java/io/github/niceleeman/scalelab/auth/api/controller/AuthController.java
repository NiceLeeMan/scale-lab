package io.github.niceleeman.scalelab.auth.api.controller;

import io.github.niceleeman.scalelab.auth.api.dto.LoginRequest;
import io.github.niceleeman.scalelab.auth.api.dto.LoginResponse;
import io.github.niceleeman.scalelab.auth.api.dto.LogoutRequest;
import io.github.niceleeman.scalelab.auth.application.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(authService.login(request));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@Valid @RequestBody LogoutRequest request, Principal principal) {
        Long userId = Long.valueOf(principal.getName());
        authService.logout(userId, request);
        return ResponseEntity.noContent().build();
    }
}
