package com.ventas.domain.exception;

/** Datos de entrada o estados que incumplen una invariante (cantidad ≤ 0, precio inválido, etc.). */
public class ValidationException extends DomainException {

    private static final long serialVersionUID = 1L;

    public ValidationException(String message) {
        super(message);
    }
}
