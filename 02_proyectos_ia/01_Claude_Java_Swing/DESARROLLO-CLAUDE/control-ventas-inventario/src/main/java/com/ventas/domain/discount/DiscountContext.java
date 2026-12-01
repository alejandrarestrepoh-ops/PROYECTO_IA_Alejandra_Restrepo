package com.ventas.domain.discount;

import com.ventas.domain.model.Customer;
import com.ventas.domain.model.Money;
import com.ventas.domain.model.SaleItem;
import java.time.LocalDate;
import java.util.List;

/** Datos que las reglas de descuento pueden consultar: quién compra, qué compra y cuándo. */
public record DiscountContext(Customer customer, List<SaleItem> items, LocalDate date) {

    public DiscountContext {
        items = List.copyOf(items);
    }

    public Money subtotal() {
        return items.stream().map(SaleItem::lineTotal).reduce(Money.ZERO, Money::plus);
    }

    public int totalUnits() {
        return items.stream().mapToInt(SaleItem::quantity).sum();
    }
}
