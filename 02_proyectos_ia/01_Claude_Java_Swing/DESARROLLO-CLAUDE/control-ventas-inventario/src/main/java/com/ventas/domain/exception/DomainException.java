package com.ventas.domain.exception;

/** Raíz de las violaciones de reglas de negocio. Su mensaje es apto para mostrarse al usuario. */
public class DomainException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public DomainException(String message) {
        super(message);
    }
}
