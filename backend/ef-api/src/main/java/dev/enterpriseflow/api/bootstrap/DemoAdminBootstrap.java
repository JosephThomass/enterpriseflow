package dev.enterpriseflow.api.bootstrap;

import dev.enterpriseflow.core.auth.RoleName;
import dev.enterpriseflow.core.auth.UserService;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Creates the demo administrator on first start, when the users table is empty and
 * EF_ADMIN_EMAIL / EF_ADMIN_PASSWORD are set. Does nothing otherwise.
 */
@Component
public class DemoAdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoAdminBootstrap.class);

    private final UserService users;
    private final String email;
    private final String password;

    public DemoAdminBootstrap(UserService users,
                              @Value("${ef.demo.admin-email:}") String email,
                              @Value("${ef.demo.admin-password:}") String password) {
        this.users = users;
        this.email = email;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (email.isBlank() || password.isBlank()) {
            log.info("Demo admin not configured (EF_ADMIN_EMAIL / EF_ADMIN_PASSWORD empty)");
            return;
        }
        if (users.count() > 0) {
            return;
        }
        users.createWithRoles(email, password, "Demo Administrator",
                List.of(RoleName.ADMIN, RoleName.MANAGER, RoleName.DEVELOPER));
        log.info("Created demo administrator {}", email);
    }
}
