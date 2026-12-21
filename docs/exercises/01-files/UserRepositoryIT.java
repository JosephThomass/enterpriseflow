package dev.enterpriseflow.core.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataIntegrityViolationException;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Exercise 1 acceptance tests. Do not modify — make them pass.
 * Note: this test will not compile until UserEntity, RoleEntity and the repositories exist.
 */
@DataJpaTest
@Testcontainers
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class UserRepositoryIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired UserRepository users;
    @Autowired RoleRepository roles;

    @Test
    void migrationSeedsTheThreeRoles() {
        assertThat(roles.findAll()).extracting(RoleEntity::getName)
                .containsExactlyInAnyOrder("ADMIN", "MANAGER", "DEVELOPER");
    }

    @Test
    void savesUserWithRoleAndFindsByEmailIgnoringCase() {
        RoleEntity dev = roles.findByName("DEVELOPER").orElseThrow();
        UserEntity user = new UserEntity("joseph@example.com", "{bcrypt}hash", "Joseph Thomas");
        user.addRole(dev);
        users.saveAndFlush(user);

        UserEntity found = users.findByEmailIgnoreCase("JOSEPH@example.com").orElseThrow();
        assertThat(found.getId()).isNotNull();
        assertThat(found.getCreatedAt()).isNotNull();
        assertThat(found.getRoles()).extracting(RoleEntity::getName).containsExactly("DEVELOPER");
    }

    @Test
    void emailMustBeUnique() {
        users.saveAndFlush(new UserEntity("dup@example.com", "h", "A"));
        assertThatThrownBy(() -> users.saveAndFlush(new UserEntity("dup@example.com", "h", "B")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
