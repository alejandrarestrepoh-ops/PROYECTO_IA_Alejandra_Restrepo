package com.ventas.application.payment;

import com.ventas.domain.model.Money;
import com.ventas.domain.model.Payment;
import com.ventas.domain.model.PaymentMethod;

/** Patrón Strategy: cada medio de pago encapsula su propio algoritmo de validación y autorización. */
public interface PaymentStrategy {

    PaymentMethod method();

    /**
     * Autoriza el cobro.
     *
     * @throws com.ventas.domain.exception.PaymentRejectedException si los datos son inválidos o el cobro es rechazado
     */
    Payment pay(Money amount, PaymentDetails details);
}
