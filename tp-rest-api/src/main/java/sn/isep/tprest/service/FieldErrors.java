package sn.isep.tprest.service;

import sn.isep.tprest.exception.InvalidDataException;

import java.util.LinkedHashMap;
import java.util.Map;

/** Accumulateur d'erreurs de validation par champ. */
public final class FieldErrors {
    private final Map<String, String> errors = new LinkedHashMap<>();

    public void add(String field, String message) { errors.putIfAbsent(field, message); }

    public void throwIfAny() {
        if (!errors.isEmpty()) {
            throw new InvalidDataException(errors);
        }
    }
}
