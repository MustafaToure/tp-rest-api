package sn.isep.tprest;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import sn.isep.tprest.entity.Role;
import sn.isep.tprest.entity.User;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class UserAdminIntegrationTest extends AbstractIntegrationTest {

    User admin;
    User user;
    String adminToken;
    String userToken;

    @BeforeEach
    void accounts() {
        admin = createUser("admin@example.test", "Password#123", Role.ADMIN);
        user = createUser("user@example.test", "Password#123", Role.USER);
        adminToken = tokenFor(admin);
        userToken = tokenFor(user);
    }

    private void login(String email, String password, int expected) throws Exception {
        mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON).content(body("email", email, "password", password)))
                .andExpect(status().is(expected));
    }

    @Test
    void adminCrudLifecycleWithoutSensitiveData() throws Exception {
        String res = send("POST", "/api/users", adminToken, body("name", " Moussa ", "email", "Moussa@Example.test",
                "password", "Password#456", "role", "ADMIN"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/users/")))
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andExpect(jsonPath("$.email").value("moussa@example.test"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(res, "$.id")).longValue();

        send("GET", "/api/users", adminToken, null).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[0].password").doesNotExist()).andExpect(jsonPath("$[0].passwordHash").doesNotExist());
        send("GET", "/api/users/" + id, adminToken, null).andExpect(status().isOk());
        send("PUT", "/api/users/" + id, adminToken, body("name", "Moussa F", "email", "moussa@example.test", "role", "USER"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.role").value("USER"));
        send("DELETE", "/api/users/" + id, adminToken, null).andExpect(status().isNoContent());
        send("GET", "/api/users/" + id, adminToken, null).andExpect(status().isNotFound());
        send("DELETE", "/api/users/" + id, adminToken, null).andExpect(status().isNotFound());
        send("PUT", "/api/users/" + id, adminToken, body("name", "Moussa F", "email", "m@example.test", "role", "USER"))
                .andExpect(status().isNotFound());
    }

    @Test
    void userRoleCannotUseUserRoutesEvenForOwnAccount() throws Exception {
        send("GET", "/api/users", userToken, null).andExpect(status().isForbidden());
        send("GET", "/api/users/" + user.getId(), userToken, null).andExpect(status().isForbidden());
        send("POST", "/api/users", userToken, body("name", "Xx", "email", "x@example.test", "password", "12345678", "role", "ADMIN"))
                .andExpect(status().isForbidden());
        send("PUT", "/api/users/" + user.getId(), userToken, body("name", "Xx", "email", "user@example.test", "role", "ADMIN"))
                .andExpect(status().isForbidden());
        send("DELETE", "/api/users/" + user.getId(), userToken, null).andExpect(status().isForbidden());
        assertThat(users.findById(user.getId()).orElseThrow().getRole()).isEqualTo(Role.USER);
    }

    @Test
    void emailConflictsOnCreateAndUpdateIncludingAfterNormalization() throws Exception {
        send("POST", "/api/users", adminToken, body("name", "Doublon", "email", "  USER@example.test ",
                "password", "Password#456", "role", "USER")).andExpect(status().isConflict());
        assertThat(users.count()).isEqualTo(2);

        send("PUT", "/api/users/" + user.getId(), adminToken, body("name", "Autre", "email", " ADMIN@example.test", "role", "USER"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.status").value(409));
        assertThat(users.findById(user.getId()).orElseThrow().getEmail()).isEqualTo("user@example.test");

        // conserver son propre email est autorise
        send("PUT", "/api/users/" + user.getId(), adminToken, body("name", "Nouveau Nom", "email", "USER@example.test", "role", "USER"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Nouveau Nom"));
    }

    @Test
    void putWithoutPasswordKeepsHashAndWithPasswordChangesLogin() throws Exception {
        String before = users.findById(user.getId()).orElseThrow().getPasswordHash();
        send("PUT", "/api/users/" + user.getId(), adminToken, body("name", "Sans MdP", "email", "user@example.test", "role", "USER"))
                .andExpect(status().isOk());
        assertThat(users.findById(user.getId()).orElseThrow().getPasswordHash()).isEqualTo(before);
        login("user@example.test", "Password#123", 200);

        send("PUT", "/api/users/" + user.getId(), adminToken, body("name", "Avec MdP", "email", "user@example.test",
                "role", "USER", "password", "NouveauMdP#789")).andExpect(status().isOk())
                .andExpect(jsonPath("$.password").doesNotExist());
        String after = users.findById(user.getId()).orElseThrow().getPasswordHash();
        assertThat(after).isNotEqualTo(before);
        login("user@example.test", "NouveauMdP#789", 200);
        login("user@example.test", "Password#123", 401);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"name\":\"Nom\",\"email\":\"user@example.test\",\"role\":\"USER\",\"password\":null}",
            "{\"name\":\"Nom\",\"email\":\"user@example.test\",\"role\":\"USER\",\"password\":\"1234567\"}",
            "{\"name\":\"Nom\",\"email\":\"user@example.test\",\"role\":\"SUPERADMIN\"}",
            "{\"name\":\"Nom\",\"email\":\"user@example.test\",\"role\":\"admin\"}",
            "{\"name\":\"Nom\",\"email\":\"user@example.test\"}",
            "{\"name\":\"Nom\",\"role\":\"USER\"}",
            "{\"email\":\"user@example.test\",\"role\":\"USER\"}",
            "{\"name\":\"Nom\",\"email\":\"mauvais\",\"role\":\"USER\"}",
            "{\"name\":\"Nom\",\"email\":\"user@example.test\",\"role\":\"USER\",\"password\":\"%s\"}"})
    void invalidPutIs400AndLeavesAccountUntouched(String json) throws Exception {
        json = json.replace("%s", "x".repeat(73));
        User before = users.findById(user.getId()).orElseThrow();
        String hash = before.getPasswordHash();
        send("PUT", "/api/users/" + user.getId(), adminToken, json).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
        User after = users.findById(user.getId()).orElseThrow();
        assertThat(after.getName()).isEqualTo(before.getName());
        assertThat(after.getEmail()).isEqualTo(before.getEmail());
        assertThat(after.getRole()).isEqualTo(Role.USER);
        assertThat(after.getPasswordHash()).isEqualTo(hash);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"name\":\"Nom\",\"email\":\"n@example.test\",\"password\":\"12345678\"}",
            "{\"name\":\"Nom\",\"email\":\"n@example.test\",\"password\":\"12345678\",\"role\":null}",
            "{\"name\":\"Nom\",\"email\":\"n@example.test\",\"password\":\"12345678\",\"role\":\"ROOT\"}",
            "{\"name\":\"Nom\",\"email\":\"n@example.test\",\"role\":\"USER\"}",
            "{\"name\":\"Nom\",\"email\":\"n@example.test\",\"password\":null,\"role\":\"USER\"}",
            "{\"name\":\"Nom\",\"email\":\"n@example.test\",\"password\":\"1234567\",\"role\":\"USER\"}",
            "{\"name\":\" \",\"email\":\"n@example.test\",\"password\":\"12345678\",\"role\":\"USER\"}",
            "{\"name\":\"Nom\",\"password\":\"12345678\",\"role\":\"USER\"}",
            "{\"name\":\"Nom\",\"email\":null,\"password\":\"12345678\",\"role\":\"USER\"}"})
    void invalidCreateIs400AndCreatesNothing(String json) throws Exception {
        send("POST", "/api/users", adminToken, json).andExpect(status().isBadRequest());
        assertThat(users.count()).isEqualTo(2);
    }

    @Test
    void passwordBoundariesOnCreate() throws Exception {
        send("POST", "/api/users", adminToken, body("name", "Limite8", "email", "l8@example.test", "password", "        ", "role", "USER"))
                .andExpect(status().isCreated());   // 8 espaces : contenu conserve tel quel
        send("POST", "/api/users", adminToken, body("name", "Limite72", "email", "l72@example.test", "password", "p".repeat(72), "role", "USER"))
                .andExpect(status().isCreated());
        send("POST", "/api/users", adminToken, body("name", "Limite73", "email", "l73@example.test", "password", "p".repeat(73), "role", "USER"))
                .andExpect(status().isBadRequest());
        login("l8@example.test", "        ", 200);
    }

    @Test
    void deletedAccountTokenGets401AndDemotedAdminLosesRightsImmediately() throws Exception {
        User second = createUser("admin2@example.test", "Password#123", Role.ADMIN);
        String secondToken = tokenFor(second);
        send("GET", "/api/users", secondToken, null).andExpect(status().isOk());

        second.setRole(Role.USER);
        users.save(second);
        send("GET", "/api/users", secondToken, null).andExpect(status().isForbidden());     // meme token, nouveau role
        send("GET", "/api/products", secondToken, null).andExpect(status().isOk());

        users.deleteById(second.getId());
        send("GET", "/api/products", secondToken, null).andExpect(status().isUnauthorized());
    }

    @Test
    void errorsNeverLeakSecrets() throws Exception {
        String res = send("POST", "/api/users", adminToken, body("name", "Nom", "email", "n@example.test",
                "password", "SecretVisible#1", "role", "NOPE")).andExpect(status().isBadRequest())
                .andReturn().getResponse().getContentAsString();
        assertThat(res).doesNotContain("SecretVisible#1").doesNotContain("password_hash").doesNotContain("Exception");
    }
}
