package com.ventas.domain.model;

import com.ventas.domain.exception.ValidationException;

/** Guardas de validación compartidas por las entidades del dominio (evita duplicar y simplifica los constructores). */
final class Require {

    private Require() {
    }

    static String text(String value, String description) {
        if (value == null || value.isBlank()) {
            throw new ValidationException("Falta " + description + ".");
        }
        return value;
    }

    static int nonNegative(int value, String description) {
        if (value < 0) {
            throw new ValidationException(description + " no puede ser negativo.");
        }
        return value;
    }
}
