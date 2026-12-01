package com.ventas.application.dto;

import com.ventas.domain.model.DiscountBreakdown;
import com.ventas.domain.model.Money;
import com.ventas.domain.model.Payment;
import com.ventas.domain.model.Sale;
import com.ventas.domain.model.SaleItem;
import java.time.Instant;
import java.util.List;

/** Vista de solo lectura de una venta: sirve tanto para el comprobante como para el historial. */
public record SaleView(String id, Instant createdAt, String customerName, List<SaleItem> items,
                       DiscountBreakdown pricing, Payment payment) {

    public static SaleView from(Sale sale) {
        return new SaleView(sale.id(), sale.createdAt(), sale.customer().name(),
                sale.items(), sale.pricing(), sale.payment());
    }

    public int units() {
        return items.stream().mapToInt(SaleItem::quantity).sum();
    }

    public Money total() {
        return pricing.total();
    }
}
