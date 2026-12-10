package com.recoveriq.backend.platform.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Dev only: creates four synthetic users when app.seed.demo-users=true. */
@Component
public class DemoUserSeeder implements CommandLineRunner {

    private final AppUserRepository users;
    private final PasswordEncoder encoder;
    private final boolean enabled;

    public DemoUserSeeder(AppUserRepository users, PasswordEncoder encoder,
                          @Value("${app.seed.demo-users:false}") boolean enabled) {
        this.users = users;
        this.encoder = encoder;
        this.enabled = enabled;
    }

    @Override
    public void run(String... args) {
        if (!enabled) {
            return;
        }
        seed("Demo Agent", "9000000001", "AGENT");
        seed("Demo L2 Manager", "9000000002", "L2_MANAGER");
        seed("Demo L1 Manager", "9000000003", "L1_MANAGER");
        seed("Demo Executive", "9000000004", "EXECUTIVE");
    }

    private void seed(String name, String phone, String role) {
        if (users.findByPhone(phone).isEmpty()) {
            users.save(new AppUser(name, phone, encoder.encode("demo1234"), role));
        }
    }
}
