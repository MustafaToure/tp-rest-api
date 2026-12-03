package sn.isep.tprest.exception;

import java.util.LinkedHashMap;
import java.util.Map;

/** Donnees invalides (400) : contient uniquement des messages par champ, jamais de valeurs. */
public class InvalidDataException extends RuntimeException {
    private final transient Map<String, String> errors;

    public InvalidDataException(Map<String, String> errors) {
        super("Données invalides");
        this.errors = new LinkedHashMap<>(errors);
    }

    public Map<String, String> getErrors() { return errors; }
}
