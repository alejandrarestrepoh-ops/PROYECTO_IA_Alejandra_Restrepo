package com.ventas.presentation.swing;

import com.ventas.application.dto.SaleView;
import com.ventas.domain.model.AppliedDiscount;
import com.ventas.domain.model.Money;
import com.ventas.domain.model.SaleItem;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Formato de dinero, fechas y comprobantes para la interfaz. */
final class Formats {

    private static final DateTimeFormatter DATE_TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());

    private Formats() {
    }

    static String money(Money value) {
        return String.format(Locale.US, "$%,.2f", value.amount());
    }

    static String dateTime(Instant instant) {
        return DATE_TIME.format(instant);
    }

    /** Comprobante en texto de ancho fijo (50 columnas); debe mostrarse con fuente monoespaciada. */
    static String receipt(SaleView sale) {
        StringBuilder out = new StringBuilder();
        out.append("Venta ").append(sale.id()).append('\n')
                .append("Fecha:   ").append(dateTime(sale.createdAt())).append('\n')
                .append("Cliente: ").append(sale.customerName()).append("\n\n");
        for (SaleItem item : sale.items()) {
            out.append(String.format("%3d x %-33s %10s", item.quantity(), item.productName(), money(item.lineTotal())))
                    .append('\n');
        }
        out.append('\n').append(amountRow("Subtotal", money(sale.pricing().subtotal())));
        for (AppliedDiscount discount : sale.pricing().discounts()) {
            out.append(amountRow(discount.description(), "-" + money(discount.amount())));
        }
        out.append(amountRow("Total pagado", money(sale.pricing().total())))
                .append("\nPago: ").append(sale.payment().method().label())
                .append(" (ref. ").append(sale.payment().reference()).append(')');
        return out.toString();
    }

    private static String amountRow(String label, String amount) {
        return String.format("%-39s %10s", label, amount) + "\n";
    }
}
