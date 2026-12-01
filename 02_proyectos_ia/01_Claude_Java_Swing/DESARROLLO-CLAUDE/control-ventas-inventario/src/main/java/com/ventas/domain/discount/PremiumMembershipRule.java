package com.ventas.domain.discount;

import java.math.BigDecimal;
import java.util.Optional;

/** Descuento fijo para clientes con membresía Premium. */
public final class PremiumMembershipRule implements DiscountRule {

    private final BigDecimal percent;

    public PremiumMembershipRule(BigDecimal percent) {
        this.percent = percent;
    }

    @Override
    public String name() {
        return "MEMBRESIA_PREMIUM";
    }

    @Override
    public Optional<Offer> evaluate(DiscountContext context) {
        return context.customer().isPremium()
                ? Optional.of(new Offer("Membresía Premium", percent))
                : Optional.empty();
    }
}
