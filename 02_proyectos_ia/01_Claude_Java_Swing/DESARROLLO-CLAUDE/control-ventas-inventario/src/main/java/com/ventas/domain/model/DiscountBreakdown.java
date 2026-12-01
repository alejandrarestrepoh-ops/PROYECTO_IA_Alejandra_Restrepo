package com.ventas.domain.model;

import java.util.List;

/** Resultado de valorar una venta: subtotal, descuentos acumulados y total a pagar. */
public record DiscountBreakdown(Money subtotal, List<AppliedDiscount> discounts, Money totalDiscount, Money total) {

    public DiscountBreakdown {
        discounts = List.copyOf(discounts);
    }
}
