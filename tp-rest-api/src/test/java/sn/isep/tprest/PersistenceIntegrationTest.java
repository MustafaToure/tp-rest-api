package sn.isep.tprest;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import sn.isep.tprest.entity.Product;
import sn.isep.tprest.entity.Role;
import sn.isep.tprest.entity.User;
import sn.isep.tprest.service.DbErrors;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Verifie sur un vrai PostgreSQL : mapping, unicite (hors controle du service) et persistance. */
class PersistenceIntegrationTest extends AbstractIntegrationTest {

    @Autowired JdbcTemplate jdbc;

    @Test
    void databaseRejectsDuplicateEmailWhenServiceCheckIsBypassed() {
        users.saveAndFlush(new User("Premier", "dup@example.test", "hash-1", Role.USER));
        assertThatThrownBy(() -> users.saveAndFlush(new User("Second", "dup@example.test", "hash-2", Role.USER)))
                .isInstanceOf(DataIntegrityViolationException.class)
                .satisfies(ex -> assertThat(DbErrors.isEmailUniqueViolation(ex)).isTrue());
        assertThat(users.count()).isEqualTo(1);
    }

    @Test
    void otherDatabaseErrorsAreNotMistakenForEmailConflicts() {
        assertThatThrownBy(() -> users.saveAndFlush(new User("N".repeat(101), "long@example.test", "h", Role.USER)))
                .isInstanceOf(DataIntegrityViolationException.class)
                .satisfies(ex -> assertThat(DbErrors.isEmailUniqueViolation(ex)).isFalse());
    }

    @Test
    void roleIsStoredAsLabelAndPriceKeepsExactScale() {
        users.saveAndFlush(new User("Admin", "a@example.test", "h", Role.ADMIN));
        products.saveAndFlush(new Product("Clavier", "d", new BigDecimal("12.30")));
        assertThat(jdbc.queryForObject("select role from users where email = 'a@example.test'", String.class)).isEqualTo("ADMIN");
        assertThat(jdbc.queryForObject("select price from products where name = 'Clavier'", BigDecimal.class))
                .isEqualByComparingTo("12.30");
        assertThat(jdbc.queryForObject(
                "select character_maximum_length from information_schema.columns where table_name='users' and column_name='email'",
                Integer.class)).isEqualTo(254);
    }

    @Test
    void dataIsReadBackFromTheDatabase() {
        Product saved = products.saveAndFlush(new Product("Persistant", null, new BigDecimal("1.00")));
        assertThat(jdbc.queryForObject("select count(*) from products where id = ?", Integer.class, saved.getId())).isEqualTo(1);
    }
}
