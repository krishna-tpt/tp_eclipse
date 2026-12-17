package com.erp.auth;

import com.erp.common.BusinessException;
import com.erp.common.CurrentUser;
import com.erp.security.AppUser;
import com.erp.security.AppUserRepository;
import com.erp.security.JwtService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthenticationManager authManager;
    private final JwtService jwt;
    private final AppUserRepository users;
    private final PasswordEncoder encoder;

    public record LoginRequest(@NotBlank String username, @NotBlank String password) {}
    public record LoginResponse(String token, String tokenType, long expiresInSeconds, String username,
                                String fullName, List<String> roles) {}
    public record ChangePasswordRequest(@NotBlank String currentPassword, @NotBlank @Size(min = 8) String newPassword) {}

    @PostMapping("/login")
    @Transactional(readOnly = true)
    public LoginResponse login(@Valid @RequestBody LoginRequest r) {
        try {
            authManager.authenticate(new UsernamePasswordAuthenticationToken(r.username(), r.password()));
        } catch (AuthenticationException e) {
            throw new BusinessException("Invalid username or password", HttpStatus.UNAUTHORIZED);
        }
        AppUser u = users.findByUsername(r.username()).orElseThrow();
        List<String> roles = u.getRoles().stream().map(Enum::name).sorted().toList();
        return new LoginResponse(jwt.generate(u.getUsername(), roles), "Bearer", jwt.expirationSeconds(),
                u.getUsername(), u.getFullName(), roles);
    }

    @PostMapping("/logout")
    public void logout(@RequestHeader(value = "Authorization", required = false) String header) {
        if (header != null && header.startsWith("Bearer ")) {
            try {
                jwt.revoke(header.substring(7));
            } catch (RuntimeException ignored) {
                // already invalid
            }
        }
    }

    @PostMapping("/change-password")
    @Transactional
    public void changePassword(@Valid @RequestBody ChangePasswordRequest r) {
        AppUser u = users.findByUsername(CurrentUser.name())
                .orElseThrow(() -> new BusinessException("User not found", HttpStatus.UNAUTHORIZED));
        if (!encoder.matches(r.currentPassword(), u.getPassword())) {
            throw new BusinessException("Current password is wrong");
        }
        u.setPassword(encoder.encode(r.newPassword()));
    }
}
