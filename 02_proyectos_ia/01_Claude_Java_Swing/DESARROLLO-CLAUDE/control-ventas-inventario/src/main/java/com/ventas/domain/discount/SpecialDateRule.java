package com.ventas.domain.discount;

import java.math.BigDecimal;
import java.time.MonthDay;
import java.util.Map;
import java.util.Optional;

/** Descuento en fechas especiales del calendario comercial (día y mes, sin año). */
public final class SpecialDateRule implements DiscountRule {

    private final Map<MonthDay, String> specialDates;
    private final BigDecimal percent;

    /** @param specialDates día-mes → nombre de la ocasión. */
    public SpecialDateRule(Map<MonthDay, String> specialDates, BigDecimal percent) {
        this.specialDates = Map.copyOf(specialDates);
        this.percent = percent;
    }

    @Override
    public String name() {
        return "FECHA_ESPECIAL";
    }

    @Override
    public Optional<Offer> evaluate(DiscountContext context) {
        return Optional.ofNullable(specialDates.get(MonthDay.from(context.date())))
                .map(occasion -> new Offer("Fecha especial: " + occasion, percent));
    }
}
