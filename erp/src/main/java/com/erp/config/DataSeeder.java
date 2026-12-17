package com.erp.config;

import com.erp.security.AppUser;
import com.erp.security.AppUserRepository;
import com.erp.security.Role;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;

/**
 * Creates the first SUPER_ADMIN when the users table is empty. The password comes from configuration
 * (app.seed.admin-password / env), so no credential hash is committed in a Flyway script.
 * Reference data (units, GST slabs, MAIN warehouse...) is created by Flyway V2__reference_data.sql.
 */
@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true", matchIfMissing = true)
@RequiredArgsConstructor
public class DataSeeder implements ApplicationRunner {
    private final AppUserRepository users;
    private final PasswordEncoder encoder;

    @Value("${app.seed.admin-username}")
    private String adminUsername;
    @Value("${app.seed.admin-password}")
    private String adminPassword;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.existsByUsername(adminUsername)) return;   // demo users (sample profile) may already exist
        AppUser u = new AppUser();
        u.setUsername(adminUsername);
        u.setPassword(encoder.encode(adminPassword));
        u.setFullName("Super Admin");
        u.setRoles(EnumSet.of(Role.SUPER_ADMIN));
        users.save(u);
    }
}
