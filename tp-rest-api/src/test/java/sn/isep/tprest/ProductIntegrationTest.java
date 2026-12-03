package sn.isep.tprest;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import sn.isep.tprest.entity.Product;
import sn.isep.tprest.entity.Role;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ProductIntegrationTest extends AbstractIntegrationTest {

    String adminToken;
    String userToken;

    @BeforeEach
    void accounts() {
        adminToken = tokenFor(createUser("admin@example.test", "Password#123", Role.ADMIN));
        userToken = tokenFor(createUser("user@example.test", "Password#123", Role.USER));
    }

    @Test
    void adminFullLifecycle() throws Exception {
        String res = send("POST", "/api/products", adminToken,
                "{\"name\":\"  Clavier \",\"description\":\"AZERTY\",\"price\":12.34}")
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", containsString("/api/products/")))
                .andExpect(jsonPath("$.name").value("Clavier"))
                .andExpect(jsonPath("$.price").value(12.34))
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(res, "$.id")).longValue();

        send("GET", "/api/products", adminToken, null).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        send("GET", "/api/products/" + id, adminToken, null).andExpect(status().isOk()).andExpect(jsonPath("$.id").value(id));
        send("PUT", "/api/products/" + id, adminToken, "{\"name\":\"Souris\",\"price\":5}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Souris"))
                .andExpect(jsonPath("$.description").doesNotExist());
        assertThat(products.findById(id).orElseThrow().getPrice()).isEqualByComparingTo("5.00");
        send("DELETE", "/api/products/" + id, adminToken, null).andExpect(status().isNoContent()).andExpect(content().string(""));
        send("GET", "/api/products/" + id, adminToken, null).andExpect(status().isNotFound());
        send("DELETE", "/api/products/" + id, adminToken, null).andExpect(status().isNotFound());
        send("PUT", "/api/products/" + id, adminToken, "{\"name\":\"Fantome\",\"price\":5}").andExpect(status().isNotFound());
        assertThat(products.count()).isZero();
    }

    @Test
    void emptyListIs200WithEmptyArray() throws Exception {
        send("GET", "/api/products", userToken, null).andExpect(status().isOk()).andExpect(content().json("[]"));
    }

    @Test
    void userCanReadButAllWritesAre403AndNothingChanges() throws Exception {
        Product p = products.save(new Product("Clavier", null, new BigDecimal("10.00")));
        send("GET", "/api/products", userToken, null).andExpect(status().isOk());
        send("GET", "/api/products/" + p.getId(), userToken, null).andExpect(status().isOk());
        send("POST", "/api/products", userToken, "{\"name\":\"X1\",\"price\":1}").andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
        send("PUT", "/api/products/" + p.getId(), userToken, "{\"name\":\"Hack\",\"price\":1}").andExpect(status().isForbidden());
        send("DELETE", "/api/products/" + p.getId(), userToken, null).andExpect(status().isForbidden());
        assertThat(products.count()).isEqualTo(1);
        assertThat(products.findById(p.getId()).orElseThrow().getName()).isEqualTo("Clavier");
    }

    @Test
    void anonymousGets401() throws Exception {
        send("GET", "/api/products", null, null).andExpect(status().isUnauthorized());
        send("POST", "/api/products", null, "{\"name\":\"X1\",\"price\":1}").andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"price\":1}", "{\"name\":null,\"price\":1}", "{\"name\":\"\",\"price\":1}", "{\"name\":\"   \",\"price\":1}",
            "{\"name\":\"a\",\"price\":1}", "{\"name\":\" a \",\"price\":1}",
            "{\"name\":\"Clavier\"}", "{\"name\":\"Clavier\",\"price\":null}", "{\"name\":\"Clavier\",\"price\":0}",
            "{\"name\":\"Clavier\",\"price\":-1}", "{\"name\":\"Clavier\",\"price\":1.234}",
            "{\"name\":\"Clavier\",\"price\":1.230}", "{\"name\":\"Clavier\",\"price\":\"abc\"}",
            "{\"name\":\"Clavier\",\"price\":1,\"id\":99}", "{\"name\":\"Clavier\",\"price\":1", "pas du json"})
    void invalidBodiesAre400OnPostAndPutAndDoNotChangeData(String json) throws Exception {
        send("POST", "/api/products", adminToken, json).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400)).andExpect(jsonPath("$.message").exists());
        assertThat(products.count()).isZero();

        Product p = products.save(new Product("Stable", "desc", new BigDecimal("3.00")));
        send("PUT", "/api/products/" + p.getId(), adminToken, json).andExpect(status().isBadRequest());
        Product after = products.findById(p.getId()).orElseThrow();
        assertThat(after.getName()).isEqualTo("Stable");
        assertThat(after.getDescription()).isEqualTo("desc");
        assertThat(after.getPrice()).isEqualByComparingTo("3.00");
    }

    @Test
    void errorFormatListsFieldErrors() throws Exception {
        send("POST", "/api/products", adminToken, "{\"name\":\"Clavier\",\"price\":-5}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Données invalides"))
                .andExpect(jsonPath("$.errors.price").value("Le prix doit être strictement positif"));
    }

    @Test
    void boundaryValuesAreAccepted() throws Exception {
        String[] bodies = {
                "{\"name\":\"ab\",\"price\":0.01}",
                "{\"name\":\"" + "a".repeat(100) + "\",\"price\":1}",
                "{\"name\":\"Clavier\",\"description\":null,\"price\":12.34}",
                "{\"name\":\"Clavier\",\"description\":\"\",\"price\":1.20}",
                "{\"name\":\"Clavier\",\"description\":\"" + "d".repeat(1000) + "\",\"price\":1}"};
        for (String b : bodies) send("POST", "/api/products", adminToken, b).andExpect(status().isCreated());
        send("POST", "/api/products", adminToken,
                "{\"name\":\"Clavier\",\"description\":\"" + "d".repeat(1001) + "\",\"price\":1}").andExpect(status().isBadRequest());
        assertThat(products.count()).isEqualTo(5);
        assertThat(products.findAll()).allSatisfy(p -> assertThat(p.getPrice().scale()).isEqualTo(2));
    }

    @Test
    void badIdIs400AndUnknownIdIs404() throws Exception {
        send("GET", "/api/products/abc", adminToken, null).andExpect(status().isBadRequest());
        send("DELETE", "/api/products/abc", adminToken, null).andExpect(status().isBadRequest());
        send("PUT", "/api/products/abc", adminToken, "{\"name\":\"Clavier\",\"price\":1}").andExpect(status().isBadRequest());
        send("GET", "/api/products/999999", adminToken, null).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }
}
