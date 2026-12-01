package com.ventas.domain.discount;

import java.math.BigDecimal;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Optional;
import java.util.TreeMap;

/** Descuento por cantidad total de unidades, por escalones (p. ej. 5+ → 5 %, 10+ → 10 %). */
public final class VolumeDiscountRule implements DiscountRule {

    private final NavigableMap<Integer, BigDecimal> tiers;

    /** @param tiers unidades mínimas → porcentaje de descuento. */
    public VolumeDiscountRule(Map<Integer, BigDecimal> tiers) {
        this.tiers = new TreeMap<>(tiers);
    }

    @Override
    public String name() {
        return "VOLUMEN";
    }

    @Override
    public Optional<Offer> evaluate(DiscountContext context) {
        return Optional.ofNullable(tiers.floorEntry(context.totalUnits()))
                .map(tier -> new Offer("Descuento por cantidad (" + tier.getKey() + "+ unidades)", tier.getValue()));
    }
}
