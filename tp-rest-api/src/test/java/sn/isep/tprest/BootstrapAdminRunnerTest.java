package sn.isep.tprest;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import sn.isep.tprest.config.BootstrapAdminRunner;
import sn.isep.tprest.entity.Role;
import sn.isep.tprest.entity.User;
import sn.isep.tprest.service.UserService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BootstrapAdminRunnerTest extends AbstractIntegrationTest {

    @Autowired UserService userService;

    private BootstrapAdminRunner runner(String name, String email, String password) {
        return new BootstrapAdminRunner(userService, users, name, email, password);
    }

    @Test
    void createsFirstAdminWithBcryptHash() {
        runner("Admin Principal", " Admin@Example.test ", "AdminPass#2026").run(null);
        User admin = users.findByEmail("admin@example.test").orElseThrow();
        assertThat(admin.getRole()).isEqualTo(Role.ADMIN);
        assertThat(encoder.matches("AdminPass#2026", admin.getPasswordHash())).isTrue();
    }

    @Test
    void changesNothingWhenAnAdminAlreadyExists() {
        User existing = createUser("root@example.test", "Password#123", Role.ADMIN);
        String hash = existing.getPasswordHash();
        runner("Autre Admin", "autre@example.test", "AdminPass#2026").run(null);
        assertThat(users.count()).isEqualTo(1);
        assertThat(users.findById(existing.getId()).orElseThrow().getPasswordHash()).isEqualTo(hash);
    }

    @Test
    void stopsWithoutPromotingWhenEmailBelongsToAUser() {
        User u = createUser("user@example.test", "Password#123", Role.USER);
        String hash = u.getPasswordHash();
        assertThatThrownBy(() -> runner("Admin", "user@example.test", "AdminPass#2026").run(null))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("déjà utilisé");
        User after = users.findById(u.getId()).orElseThrow();
        assertThat(after.getRole()).isEqualTo(Role.USER);
        assertThat(after.getPasswordHash()).isEqualTo(hash);
        assertThat(users.count()).isEqualTo(1);
    }

    @Test
    void failsOnInvalidOrMissingVariablesWithoutEchoingThePassword() {
        assertThatThrownBy(() -> runner("", "", "court").run(null))
                .isInstanceOf(IllegalStateException.class)
                .satisfies(ex -> assertThat(ex.getMessage()).doesNotContain("court"));
        assertThat(users.count()).isZero();
    }
}
