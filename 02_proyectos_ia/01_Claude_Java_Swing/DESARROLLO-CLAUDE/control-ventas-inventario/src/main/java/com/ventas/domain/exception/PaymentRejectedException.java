package com.ventas.domain.exception;

/** El medio de pago rechazó la operación o los datos de pago son inválidos. */
public class PaymentRejectedException extends DomainException {

    private static final long serialVersionUID = 1L;

    public PaymentRejectedException(String reason) {
        super(reason);
    }
}
