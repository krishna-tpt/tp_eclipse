package com.erp.auth;

import com.erp.common.BusinessException;
import com.erp.common.CurrentUser;
import com.erp.common.NotFoundException;
import com.erp.security.AppUser;
import com.erp.security.AppUserRepository;
import com.erp.security.Perm;
import com.erp.security.Role;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@Transactional
public class UserController {
    private final AppUserRepository users;
    private final PasswordEncoder encoder;

    public record UserDto(Long id, String username, String fullName, String email, boolean active, List<String> roles) {}
    public record CreateUserRequest(@NotBlank String username, @NotBlank @Size(min = 8) String password,
                                    String fullName, String email, @NotEmpty Set<Role> roles) {}
    public record UpdateUserRequest(String fullName, String email, Set<Role> roles, Boolean active) {}
    public record ResetPasswordRequest(@NotBlank @Size(min = 8) String newPassword) {}

    private static UserDto dto(AppUser u) {
        return new UserDto(u.getId(), u.getUsername(), u.getFullName(), u.getEmail(), u.isActive(),
                u.getRoles().stream().map(Enum::name).sorted().toList());
    }

    private void guardSuperAdmin(Set<Role> roles) {
        if (roles != null && roles.contains(Role.SUPER_ADMIN)) {
            Authentication a = SecurityContextHolder.getContext().getAuthentication();
            boolean isSuper = a != null && a.getAuthorities().stream().anyMatch(x -> x.getAuthority().equals("ROLE_SUPER_ADMIN"));
            if (!isSuper) throw new BusinessException("Only SUPER_ADMIN can assign SUPER_ADMIN role", HttpStatus.FORBIDDEN);
        }
    }

    @GetMapping
    @Perm.AdminOnly
    @Transactional(readOnly = true)
    public Page<UserDto> list(Pageable p) {
        return users.findAll(p).map(UserController::dto);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Perm.AdminOnly
    public UserDto create(@Valid @RequestBody CreateUserRequest r) {
        if (users.existsByUsername(r.username())) throw new BusinessException("Username already exists", HttpStatus.CONFLICT);
        guardSuperAdmin(r.roles());
        AppUser u = new AppUser();
        u.setUsername(r.username());
        u.setPassword(encoder.encode(r.password()));
        u.setFullName(r.fullName());
        u.setEmail(r.email());
        u.setRoles(EnumSet.copyOf(r.roles()));
        return dto(users.save(u));
    }

    @PutMapping("/{id}")
    @Perm.AdminOnly
    public UserDto update(@PathVariable Long id, @RequestBody UpdateUserRequest r) {
        AppUser u = users.findById(id).orElseThrow(() -> new NotFoundException("User", id));
        if (r.fullName() != null) u.setFullName(r.fullName());
        if (r.email() != null) u.setEmail(r.email());
        if (r.roles() != null && !r.roles().isEmpty()) {
            guardSuperAdmin(r.roles());
            u.setRoles(EnumSet.copyOf(r.roles()));
        }
        if (r.active() != null) {
            if (!r.active() && u.getUsername().equals(CurrentUser.name()))
                throw new BusinessException("You cannot deactivate yourself");
            u.setActive(r.active());
        }
        return dto(u);
    }

    @PostMapping("/{id}/reset-password")
    @Perm.AdminOnly
    public void resetPassword(@PathVariable Long id, @Valid @RequestBody ResetPasswordRequest r) {
        AppUser u = users.findById(id).orElseThrow(() -> new NotFoundException("User", id));
        u.setPassword(encoder.encode(r.newPassword()));
    }

    @GetMapping("/me")
    @Transactional(readOnly = true)
    public UserDto me() {
        return dto(users.findByUsername(CurrentUser.name()).orElseThrow(() -> new NotFoundException("User", CurrentUser.name())));
    }
}
