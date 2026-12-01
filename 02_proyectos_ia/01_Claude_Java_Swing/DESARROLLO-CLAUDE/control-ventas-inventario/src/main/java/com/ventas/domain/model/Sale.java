package com.ventas.domain.model;

import com.ventas.domain.exception.ValidationException;
import java.time.Instant;
import java.util.List;

/** Venta confirmada (tabla VENTA). Inmutable: una vez registrada no se modifica. */
public record Sale(String id, Instant createdAt, Customer customer, List<SaleItem> items,
                   DiscountBreakdown pricing, Payment payment) {

    public Sale {
        items = List.copyOf(items);
        if (items.isEmpty()) {
            throw new ValidationException("Una venta debe incluir al menos un producto.");
        }
    }
}
