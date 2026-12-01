package com.ventas.domain.exception;

/** La entidad referenciada (producto, cliente...) no existe. */
public class EntityNotFoundException extends DomainException {

    private static final long serialVersionUID = 1L;

    public EntityNotFoundException(String entity, String id) {
        super(entity + " no encontrado: " + id + ".");
    }
}
