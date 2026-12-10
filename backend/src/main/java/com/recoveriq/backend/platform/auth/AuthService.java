package com.recoveriq.backend.platform.auth;

import com.recoveriq.backend.platform.auth.dto.AuthResponse;
import com.recoveriq.backend.platform.auth.dto.LoginRequest;
import com.recoveriq.backend.platform.common.exception.UnauthorizedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class AuthService {

    private final AppUserRepository users;
    private final PasswordEncoder encoder;
    private final JwtUtil jwt;

    public AuthService(AppUserRepository users, PasswordEncoder encoder, JwtUtil jwt) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
    }

    public AuthResponse login(LoginRequest req) {
        AppUser user = users.findByPhone(req.phone())
                .orElseThrow(() -> new UnauthorizedException("Invalid credentials."));
        if (!encoder.matches(req.password(), user.getPasswordHash())) {
            throw new UnauthorizedException("Invalid credentials.");
        }
        String token = jwt.generate(user.getId(), user.getRole());
        return new AuthResponse(token, user.getRole(), user.getId(), user.getName());
    }

    /** The token only says WHO; the role is read from the database on every request. */
    @Transactional(readOnly = true)
    public Optional<AuthenticatedUser> loadAuthenticatedUser(Long userId) {
        return users.findById(userId).map(u -> new AuthenticatedUser(u.getId(), u.getRole()));
    }
}
