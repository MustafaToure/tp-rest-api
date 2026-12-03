package sn.isep.tprest;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.containers.PostgreSQLContainer;
import sn.isep.tprest.entity.Role;
import sn.isep.tprest.entity.User;
import sn.isep.tprest.repository.ProductRepository;
import sn.isep.tprest.repository.UserRepository;
import sn.isep.tprest.security.JwtService;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/** Base des tests d'integration : vraie securite, vrai PostgreSQL (Testcontainers, base separee de la demo). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("tp")
public abstract class AbstractIntegrationTest {

    protected static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");
    protected static final String JWT_SECRET;

    static {
        POSTGRES.start();
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);          // cle generee a l'execution, jamais ecrite en dur
        JWT_SECRET = Base64.getEncoder().encodeToString(bytes);
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        r.add("spring.datasource.username", POSTGRES::getUsername);
        r.add("spring.datasource.password", POSTGRES::getPassword);
        r.add("app.jwt.secret-base64", () -> JWT_SECRET);
        r.add("app.jwt.ttl-seconds", () -> "900");
    }

    @Autowired protected MockMvc mvc;
    @Autowired protected ObjectMapper om;
    @Autowired protected UserRepository users;
    @Autowired protected ProductRepository products;
    @Autowired protected PasswordEncoder encoder;
    @Autowired protected JwtService jwt;

    @BeforeEach
    void cleanDatabase() {
        products.deleteAll();
        users.deleteAll();
    }

    protected User createUser(String email, String password, Role role) {
        return users.save(new User("Utilisateur Test", email, encoder.encode(password), role));
    }

    protected String tokenFor(User user) {
        return jwt.generateToken(user.getId());
    }

    protected String body(Object... keyValues) throws Exception {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) map.put((String) keyValues[i], keyValues[i + 1]);
        return om.writeValueAsString(map);
    }

    protected ResultActions send(String method, String url, String token, String json) throws Exception {
        var builder = switch (method) {
            case "GET" -> get(url);
            case "POST" -> post(url);
            case "PUT" -> put(url);
            case "DELETE" -> delete(url);
            default -> throw new IllegalArgumentException(method);
        };
        if (token != null) builder.header("Authorization", "Bearer " + token);
        if (json != null) builder.contentType(APPLICATION_JSON).content(json);
        return mvc.perform(builder);
    }
}
