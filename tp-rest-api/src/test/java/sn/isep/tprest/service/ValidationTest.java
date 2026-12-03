package sn.isep.tprest.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import sn.isep.tprest.exception.InvalidDataException;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ValidationTest {

    private static boolean valid(java.util.function.Consumer<FieldErrors> c) {
        FieldErrors e = new FieldErrors();
        c.accept(e);
        try { e.throwIfAny(); return true; } catch (InvalidDataException ex) { return false; }
    }

    @Test
    void nameIsTrimmedAndBounded() {
        FieldErrors e = new FieldErrors();
        assertThat(Validation.name("  Clavier  ", e)).isEqualTo("Clavier");
        assertThat(Validation.name("ab", e)).isEqualTo("ab");
        assertThat(Validation.name("a".repeat(100), e)).hasSize(100);
        assertThat(valid(x -> Validation.name(null, x))).isFalse();
        assertThat(valid(x -> Validation.name("", x))).isFalse();
        assertThat(valid(x -> Validation.name("     ", x))).isFalse();
        assertThat(valid(x -> Validation.name(" a ", x))).isFalse();                 // 1 caractere apres nettoyage
        assertThat(valid(x -> Validation.name("a".repeat(101), x))).isFalse();
        assertThat(valid(x -> Validation.name(" " + "a".repeat(100) + " ", x))).isTrue();
    }

    @Test
    void emailIsNormalizedAndChecked() {
        FieldErrors e = new FieldErrors();
        assertThat(Validation.email("  Awa.Diop@Example.TEST ", e)).isEqualTo("awa.diop@example.test");
        // 254 caracteres : local 64 + '@' + domaine de 189 (labels <= 63)
        String local = "a".repeat(64);
        String domain = "b".repeat(63) + "." + "c".repeat(63) + "." + "d".repeat(57) + ".com";
        String email254 = local + "@" + domain;
        assertThat(email254).hasSize(254);
        assertThat(valid(x -> Validation.email(email254, x))).isTrue();
        assertThat(valid(x -> Validation.email(email254 + "e", x))).isFalse();       // 255
        assertThat(valid(x -> Validation.email(null, x))).isFalse();
        assertThat(valid(x -> Validation.email("sans-arobase", x))).isFalse();
        assertThat(valid(x -> Validation.email("a@b", x))).isFalse();
        assertThat(valid(x -> Validation.email("a@@b.com", x))).isFalse();
        assertThat(valid(x -> Validation.email("a b@c.com", x))).isFalse();
        assertThat(valid(x -> Validation.email("a@-b.com", x))).isFalse();
        assertThat(valid(x -> Validation.email("   ", x))).isFalse();
    }

    @Test
    void passwordIsNeverTrimmed() {
        FieldErrors e = new FieldErrors();
        assertThat(Validation.password("  abcd  ", e)).isEqualTo("  abcd  ");
        assertThat(Validation.password("12345678", e)).isEqualTo("12345678");
        assertThat(Validation.password("x".repeat(72), e)).hasSize(72);
        assertThat(valid(x -> Validation.password(null, x))).isFalse();
        assertThat(valid(x -> Validation.password("1234567", x))).isFalse();
        assertThat(valid(x -> Validation.password("x".repeat(73), x))).isFalse();
        assertThat(valid(x -> Validation.password("é".repeat(40), x))).isFalse();    // 80 octets > limite BCrypt
    }

    @ParameterizedTest
    @ValueSource(strings = {"0.01", "1", "12.34", "1.20", "99999999999999999.99"})
    void validPrices(String p) {
        FieldErrors e = new FieldErrors();
        BigDecimal result = Validation.price(new BigDecimal(p), e);
        assertThat(result).isNotNull();
        assertThat(result.scale()).isEqualTo(2);
        assertThat(result).isEqualByComparingTo(p);
        assertThat(valid(x -> Validation.price(new BigDecimal(p), x))).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "0.00", "-1", "-0.01", "1.234", "1.230", "1.2300", "100000000000000000.00"})
    void invalidPrices(String p) {
        assertThat(valid(x -> Validation.price(new BigDecimal(p), x))).isFalse();
    }

    @Test
    void nullPriceAndDescriptionRules() {
        assertThat(valid(x -> Validation.price(null, x))).isFalse();
        assertThat(valid(x -> Validation.description(null, x))).isTrue();
        assertThat(valid(x -> Validation.description("", x))).isTrue();
        assertThat(valid(x -> Validation.description("d".repeat(1000), x))).isTrue();
        assertThat(valid(x -> Validation.description("d".repeat(1001), x))).isFalse();
        assertThatThrownBy(() -> { FieldErrors e = new FieldErrors(); Validation.role(null, e); e.throwIfAny(); })
                .isInstanceOf(InvalidDataException.class);
    }
}
