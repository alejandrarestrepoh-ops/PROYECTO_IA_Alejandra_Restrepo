package com.ventas.application.usecase;

import com.ventas.domain.discount.DiscountContext;
import com.ventas.domain.discount.DiscountEngine;
import com.ventas.domain.model.Customer;
import com.ventas.domain.model.DiscountBreakdown;
import com.ventas.domain.model.SaleItem;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/**
 * Servicio de aplicación que valora una venta (subtotal + descuentos acumulados) con la fecha del reloj inyectado.
 * Lo comparten la cotización y la confirmación para garantizar que el total mostrado es el total cobrado.
 */
public final class SalePricingService {

    private final DiscountEngine engine;
    private final Clock clock;

    public SalePricingService(DiscountEngine engine, Clock clock) {
        this.engine = engine;
        this.clock = clock;
    }

    public DiscountBreakdown price(Customer customer, List<SaleItem> items) {
        return engine.calculate(new DiscountContext(customer, items, LocalDate.now(clock)));
    }
}
