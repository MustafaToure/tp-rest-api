package sn.isep.tprest.service;

import sn.isep.tprest.entity.Role;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Pattern;

/** Regles de validation / normalisation (etape IV). Les methodes renvoient la valeur nettoyee. */
public final class Validation {

    private static final Pattern EMAIL_LOCAL =
            Pattern.compile("[A-Za-z0-9!#$%&'*+/=?^_`{|}~-]+(\\.[A-Za-z0-9!#$%&'*+/=?^_`{|}~-]+)*");
    private static final Pattern EMAIL_LABEL = Pattern.compile("[a-z0-9]([a-z0-9-]*[a-z0-9])?");

    private Validation() { }

    public static String name(String raw, FieldErrors e) {
        if (raw == null) { e.add("name", "Le nom est obligatoire"); return null; }
        String v = raw.strip();
        if (v.isEmpty()) { e.add("name", "Le nom ne doit pas être vide"); return null; }
        int len = v.codePointCount(0, v.length());
        if (len < 2 || len > 100) {
            e.add("name", "Le nom doit contenir entre 2 et 100 caractères");
            return null;
        }
        return v;
    }

    public static String normalizeEmail(String raw) {
        return raw.strip().toLowerCase(Locale.ROOT);
    }

    public static String email(String raw, FieldErrors e) {
        if (raw == null) { e.add("email", "L'email est obligatoire"); return null; }
        String v = normalizeEmail(raw);
        if (v.isEmpty()) { e.add("email", "L'email ne doit pas être vide"); return null; }
        if (v.length() > 254) { e.add("email", "L'email ne doit pas dépasser 254 caractères"); return null; }
        if (!isValidEmail(v)) { e.add("email", "Le format de l'email est invalide"); return null; }
        return v;
    }

    static boolean isValidEmail(String v) {
        int at = v.indexOf('@');
        if (at <= 0 || at != v.lastIndexOf('@')) return false;
        String local = v.substring(0, at);
        String domain = v.substring(at + 1);
        if (local.length() > 64 || !EMAIL_LOCAL.matcher(local).matches()) return false;
        if (domain.length() > 253) return false;
        String[] labels = domain.split("\\.", -1);
        if (labels.length < 2) return false;
        for (String l : labels) {
            if (l.isEmpty() || l.length() > 63 || !EMAIL_LABEL.matcher(l).matches()) return false;
        }
        return true;
    }

    /** Le mot de passe n'est jamais modifie (espaces conserves). */
    public static String password(String raw, FieldErrors e) {
        if (raw == null) { e.add("password", "Le mot de passe est obligatoire et ne peut pas être null"); return null; }
        int len = raw.codePointCount(0, raw.length());
        if (len < 8) { e.add("password", "Le mot de passe doit contenir au moins 8 caractères"); return null; }
        if (len > 72) { e.add("password", "Le mot de passe doit contenir au plus 72 caractères"); return null; }
        if (!fitsBcrypt(raw)) {
            e.add("password", "Le mot de passe dépasse 72 octets une fois encodé en UTF-8 (limite de BCrypt)");
            return null;
        }
        return raw;
    }

    /** BCrypt ne traite que les 72 premiers octets. */
    public static boolean fitsBcrypt(String password) {
        return password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }

    public static String description(String raw, FieldErrors e) {
        if (raw == null) return null;
        if (raw.codePointCount(0, raw.length()) > 1000) {
            e.add("description", "La description ne doit pas dépasser 1000 caractères");
            return null;
        }
        return raw;
    }

    public static BigDecimal price(BigDecimal p, FieldErrors e) {
        if (p == null) { e.add("price", "Le prix est obligatoire"); return null; }
        if (p.signum() <= 0) { e.add("price", "Le prix doit être strictement positif"); return null; }
        if (p.scale() > 2) { e.add("price", "Le prix ne doit pas avoir plus de deux décimales"); return null; }
        if (p.precision() - p.scale() > 17) { e.add("price", "Le prix est trop élevé"); return null; }
        return p.setScale(2);
    }

    public static Role role(Role r, FieldErrors e) {
        if (r == null) { e.add("role", "Le rôle est obligatoire (USER ou ADMIN)"); return null; }
        return r;
    }
}
