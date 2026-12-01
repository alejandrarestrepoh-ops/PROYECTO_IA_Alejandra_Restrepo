package com.ventas.domain.discount;

import com.ventas.domain.exception.ValidationException;
import com.ventas.domain.model.AppliedDiscount;
import com.ventas.domain.model.DiscountBreakdown;
import com.ventas.domain.model.Money;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Motor de reglas de descuento acumulables.
 * <ul>
 *   <li>Las reglas se evalúan en orden y cada una se calcula sobre el monto restante (cascada).</li>
 *   <li>El descuento total está limitado por un tope (porcentaje del subtotal) para proteger el margen.</li>
 * </ul>
 */
public final class DiscountEngine {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final List<DiscountRule> rules;
    private final BigDecimal maxTotalPercent;

    public DiscountEngine(List<DiscountRule> rules, BigDecimal maxTotalPercent) {
        if (maxTotalPercent.signum() < 0 || maxTotalPercent.compareTo(HUNDRED) > 0) {
            throw new ValidationException("El tope de descuento debe estar entre 0 y 100 %.");
        }
        this.rules = List.copyOf(rules);
        this.maxTotalPercent = maxTotalPercent;
    }

    public DiscountBreakdown calculate(DiscountContext context) {
        Money subtotal = context.subtotal();
        Money remainingAllowance = subtotal.percentage(maxTotalPercent);
        Money running = subtotal;
        List<AppliedDiscount> applied = new ArrayList<>();

        for (DiscountRule rule : rules) {
            Optional<DiscountRule.Offer> offer = rule.evaluate(context);
            if (offer.isEmpty()) {
                continue;
            }
            Money amount = running.percentage(offer.get().percent()).min(remainingAllowance);
            if (amount.isPositive()) {
                applied.add(new AppliedDiscount(rule.name(), offer.get().description(), amount));
                running = running.minus(amount);
                remainingAllowance = remainingAllowance.minus(amount);
            }
        }
        return new DiscountBreakdown(subtotal, applied, subtotal.minus(running), running);
    }
}
