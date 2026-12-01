package com.ventas.domain.model;

import java.time.Instant;

/** Pago aprobado asociado a una venta (tabla PAGO). Nunca contiene datos sensibles del medio de pago. */
public record Payment(PaymentMethod method, String reference, Money amount, Instant processedAt) {
}
