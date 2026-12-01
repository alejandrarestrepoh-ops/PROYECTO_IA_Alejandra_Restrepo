package com.ventas.application.dto;

import com.ventas.application.payment.PaymentDetails;
import com.ventas.domain.exception.ValidationException;
import java.util.List;
import java.util.Objects;

/** Comando de entrada del caso de uso «Confirmar venta». Se valida a sí mismo al construirse. */
public record ConfirmSaleCommand(String customerId, List<SaleLineRequest> lines, PaymentDetails payment) {

    public ConfirmSaleCommand {
        Objects.requireNonNull(customerId, "customerId");
        Objects.requireNonNull(payment, "payment");
        lines = List.copyOf(lines);
        if (lines.isEmpty()) {
            throw new ValidationException("Agrega al menos un producto al carrito antes de confirmar la venta.");
        }
    }
}
