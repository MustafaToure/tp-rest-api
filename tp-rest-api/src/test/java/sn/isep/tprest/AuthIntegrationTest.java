package sn.isep.tprest;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.MvcResult;
import sn.isep.tprest.entity.Role;
import sn.isep.tprest.entity.User;

import javax.crypto.SecretKey;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AuthIntegrationTest extends AbstractIntegrationTest {

    @Test
    void registerCreatesUserRoleAndNormalizesWithoutLeakingSecrets() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(APPLICATION_JSON)
                        .content(body("name", "  Awa  ", "email", "  AWA@Example.TEST ", "password", " pass word 1 ")))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/users/")))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.name").value("Awa"))
                .andExpect(jsonPath("$.email").value("awa@example.test"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
        User u = users.findByEmail("awa@example.test").orElseThrow();
        assertThat(u.getRole()).isEqualTo(Role.USER);
        assertThat(encoder.matches(" pass word 1 ", u.getPasswordHash())).isTrue();   // espaces conserves
        assertThat(u.getPasswordHash()).startsWith("$2");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"name\":\"Awa\",\"email\":\"a@example.test\",\"password\":\"12345678\",\"role\":\"ADMIN\"}",
            "{\"name\":\"Awa\",\"email\":\"a@example.test\",\"password\":\"12345678\",\"role\":\"USER\"}",
            "{\"name\":\"Awa\",\"email\":\"a@example.test\",\"password\":\"1234567\"}",
            "{\"name\":\"Awa\",\"email\":\"a@example.test\"}",
            "{\"name\":\"A\",\"email\":\"a@example.test\",\"password\":\"12345678\"}",
            "{\"name\":\"Awa\",\"email\":\"pas-un-email\",\"password\":\"12345678\"}",
            "{pas du json"})
    void registerRejectsInvalidBodiesAndCreatesNothing(String json) throws Exception {
        mvc.perform(post("/api/auth/register").contentType(APPLICATION_JSON).content(json))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").exists());
        assertThat(users.count()).isZero();
    }

    @Test
    void registerDuplicateEmailAfterNormalizationIs409() throws Exception {
        createUser("awa@example.test", "Password#123", Role.USER);
        mvc.perform(post("/api/auth/register").contentType(APPLICATION_JSON)
                        .content(body("name", "Awa", "email", " AWA@EXAMPLE.TEST", "password", "12345678")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
        assertThat(users.count()).isEqualTo(1);
    }

    @Test
    void loginSuccessReturnsBearerTokenWithoutSessionOrCookie() throws Exception {
        createUser("awa@example.test", "Password#123", Role.USER);
        MvcResult res = mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON)
                        .content(body("email", "  AWA@example.test ", "password", "Password#123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(900))
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(header().doesNotExist("Set-Cookie"))
                .andReturn();
        assertThat(res.getRequest().getSession(false)).isNull();
    }

    @Test
    void loginFailuresShareTheSameGeneric401() throws Exception {
        createUser("awa@example.test", "Password#123", Role.USER);
        String unknown = mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON)
                        .content(body("email", "inconnu@example.test", "password", "Password#123")))
                .andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String wrong = mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON)
                        .content(body("email", "awa@example.test", "password", "mauvais-mot-de-passe")))
                .andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(om.readTree(unknown).get("message")).isEqualTo(om.readTree(wrong).get("message"));
    }

    @Test
    void loginMalformedBodyIs400() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON).content("{oups"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON).content("{\"email\":\"a@example.test\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void protectedRouteRejectsMissingAlteredUnsignedExpiredAndMalformedTokens() throws Exception {
        User admin = createUser("admin@example.test", "Password#123", Role.ADMIN);
        String valid = tokenFor(admin);
        send("GET", "/api/products", valid, null).andExpect(status().isOk());

        send("GET", "/api/products", null, null).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        String[] p = valid.split("\\.");
        String forged = Base64.getUrlEncoder().withoutPadding().encodeToString(
                ("{\"sub\":\"" + admin.getId() + "\",\"exp\":9999999999}").getBytes(StandardCharsets.UTF_8));
        send("GET", "/api/products", p[0] + "." + forged + "." + p[2], null).andExpect(status().isUnauthorized());

        String unsigned = Jwts.builder().subject(String.valueOf(admin.getId()))
                .expiration(Date.from(Instant.now().plusSeconds(600))).compact();
        send("GET", "/api/products", unsigned, null).andExpect(status().isUnauthorized());

        SecretKey key = Keys.hmacShaKeyFor(Base64.getDecoder().decode(JWT_SECRET));
        String expired = Jwts.builder().subject(String.valueOf(admin.getId()))
                .issuedAt(Date.from(Instant.now().minusSeconds(120)))
                .expiration(Date.from(Instant.now().minusSeconds(60)))
                .signWith(key, Jwts.SIG.HS256).compact();
        send("GET", "/api/products", expired, null).andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(APPLICATION_JSON));

        send("GET", "/api/products", "n'importe-quoi", null).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/products").header("Authorization", "Bearer Bearer " + valid))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void documentationIsPublicAndDeclaresBearerSecurity() throws Exception {
        String doc = mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").exists())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.bearerFormat").value("JWT"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        var root = om.readTree(doc);
        assertThat(root.at("/paths/~1api~1users/get/security").isEmpty()).isFalse();
        assertThat(root.at("/paths/~1api~1products/post/security").isEmpty()).isFalse();
        for (String publicPath : new String[]{"~1api~1auth~1login", "~1api~1auth~1register"}) {
            var sec = root.at("/paths/" + publicPath + "/post/security");
            assertThat(sec.isMissingNode() || sec.isEmpty()).isTrue();
        }
        mvc.perform(get("/swagger-ui.html")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    }
}
