package com.ventas.domain.discount;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ventas.domain.model.Customer;
import com.ventas.domain.model.DiscountBreakdown;
import com.ventas.domain.model.MembershipType;
import com.ventas.domain.model.Money;
import com.ventas.domain.model.SaleItem;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.MonthDay;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Prueba clave 2: el motor de reglas acumula descuentos en cascada y respeta el tope máximo. */
class DiscountEngineTest {

    private static final LocalDate CHRISTMAS_EVE = LocalDate.of(2026, 12, 24);
    private static final LocalDate ORDINARY_DAY = LocalDate.of(2026, 3, 10);
    private static final Customer PREMIUM = new Customer("C-1", "Ana", "ana@correo.com", MembershipType.PREMIUM);
    private static final Customer STANDARD = new Customer("C-2", "Luis", "luis@correo.com", MembershipType.STANDARD);

    private static DiscountEngine engineWithCap(String capPercent) {
        return new DiscountEngine(List.of(
                new VolumeDiscountRule(Map.of(5, new BigDecimal("5"), 10, new BigDecimal("10"))),
                new PremiumMembershipRule(new BigDecimal("8")),
                new SpecialDateRule(Map.of(MonthDay.of(12, 24), "Nochebuena"), new BigDecimal("5"))),
                new BigDecimal(capPercent));
    }

    private static DiscountContext purchase(Customer customer, int units, LocalDate date) {
        return new DiscountContext(customer,
                List.of(new SaleItem("P-1", "Teclado", Money.of("100.00"), units)), date);
    }

    @Test
    @DisplayName("Cantidad + Premium + fecha especial se acumulan en cascada sobre el monto restante")
    void stackableDiscountsAreAppliedInCascade() {
        DiscountBreakdown result = engineWithCap("30").calculate(purchase(PREMIUM, 10, CHRISTMAS_EVE));

        assertEquals(Money.of("1000.00"), result.subtotal());
        assertEquals(3, result.discounts().size());
        // 10 % de 1000 = 100 → 8 % de 900 = 72 → 5 % de 828 = 41.40
        assertEquals(Money.of("213.40"), result.totalDiscount());
        assertEquals(Money.of("786.60"), result.total());
    }

    @Test
    @DisplayName("Sin reglas aplicables el total es igual al subtotal")
    void noDiscountWhenNoRuleApplies() {
        DiscountBreakdown result = engineWithCap("30").calculate(purchase(STANDARD, 2, ORDINARY_DAY));

        assertTrue(result.discounts().isEmpty());
        assertEquals(result.subtotal(), result.total());
    }

    @Test
    @DisplayName("El descuento total nunca supera el tope configurado")
    void totalDiscountNeverExceedsTheCap() {
        DiscountBreakdown result = engineWithCap("15").calculate(purchase(PREMIUM, 10, CHRISTMAS_EVE));

        assertEquals(Money.of("150.00"), result.totalDiscount());
        assertEquals(Money.of("850.00"), result.total());
        assertEquals(2, result.discounts().size());
    }
}
