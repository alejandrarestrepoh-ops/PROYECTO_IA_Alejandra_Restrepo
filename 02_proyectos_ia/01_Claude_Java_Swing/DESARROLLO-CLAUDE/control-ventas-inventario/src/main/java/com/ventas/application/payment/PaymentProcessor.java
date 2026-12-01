package com.ventas.application.payment;

import com.ventas.domain.exception.PaymentRejectedException;
import com.ventas.domain.model.Money;
import com.ventas.domain.model.Payment;
import com.ventas.domain.model.PaymentMethod;
import java.util.Collection;
import java.util.EnumMap;
import java.util.Map;

/** Contexto del patrón Strategy: elige la estrategia según el medio de pago, sin condicionales por tipo. */
public final class PaymentProcessor {

    private final Map<PaymentMethod, PaymentStrategy> strategies = new EnumMap<>(PaymentMethod.class);

    public PaymentProcessor(Collection<PaymentStrategy> available) {
        available.forEach(strategy -> strategies.put(strategy.method(), strategy));
    }

    public Payment process(Money amount, PaymentDetails details) {
        PaymentStrategy strategy = strategies.get(details.method());
        if (strategy == null) {
            throw new PaymentRejectedException("El método de pago «" + details.method().label() + "» no está disponible.");
        }
        return strategy.pay(amount, details);
    }
}
