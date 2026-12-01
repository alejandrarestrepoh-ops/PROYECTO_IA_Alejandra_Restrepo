package com.ventas.domain.discount;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * Regla de descuento enchufable (Open/Closed): agregar una regla nueva no modifica el motor.
 * La regla solo decide SI aplica y con qué porcentaje; el cálculo monetario lo centraliza el motor.
 */
public interface DiscountRule {

    /** Propuesta de descuento: texto legible para el cliente y porcentaje de 0 a 100. */
    record Offer(String description, BigDecimal percent) {
    }

    String name();

    Optional<Offer> evaluate(DiscountContext context);
}
