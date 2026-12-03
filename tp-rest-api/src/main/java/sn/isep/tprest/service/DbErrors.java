package sn.isep.tprest.service;

import java.sql.SQLException;
import java.util.Locale;

/** Identifie precisement la violation de l'unicite de l'email (et pas n'importe quelle erreur SQL). */
public final class DbErrors {
    public static final String EMAIL_CONSTRAINT = "uk_users_email";

    private DbErrors() { }

    public static boolean isEmailUniqueViolation(Throwable t) {
        for (Throwable c = t; c != null; c = c.getCause()) {
            if (c instanceof org.hibernate.exception.ConstraintViolationException cve) {
                String n = cve.getConstraintName();
                if (n != null && n.toLowerCase(Locale.ROOT).contains(EMAIL_CONSTRAINT)) return true;
            }
            if (c instanceof SQLException sq && "23505".equals(sq.getSQLState())
                    && sq.getMessage() != null && sq.getMessage().contains(EMAIL_CONSTRAINT)) {
                return true;
            }
        }
        return false;
    }
}
