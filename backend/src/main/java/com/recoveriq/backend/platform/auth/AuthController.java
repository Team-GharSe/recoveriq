package com.recoveriq.backend.platform.auth;

import com.recoveriq.backend.platform.auth.dto.AuthResponse;
import com.recoveriq.backend.platform.auth.dto.LoginRequest;
import com.recoveriq.backend.platform.common.dto.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1")
public class AuthController {

    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    @PostMapping("/auth/login")
    public ApiResponse<AuthResponse> login(@Valid @RequestBody LoginRequest req) {
        return ApiResponse.ok(auth.login(req));
    }

    /** The "protected endpoint" for the sprint check: 401 without a token, 200 with one. */
    @GetMapping("/me")
    public ApiResponse<AuthenticatedUser> me(@AuthenticationPrincipal AuthenticatedUser user) {
        return ApiResponse.ok(user);
    }
}
