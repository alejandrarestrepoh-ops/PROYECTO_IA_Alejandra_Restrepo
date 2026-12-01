package com.ventas.presentation.swing;

import com.ventas.domain.model.AppliedDiscount;
import com.ventas.domain.model.DiscountBreakdown;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.GridLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

/** Resumen en vivo de la venta: subtotal, cada descuento aplicado y total a pagar. */
final class OrderSummary {

    private static final String HINT = "Agrega productos para ver el total y los descuentos aplicados.";
    private static final float TOTAL_FONT_SIZE = 17f;

    private final JPanel root = new JPanel(new BorderLayout());
    private final JPanel rows = new JPanel(new GridLayout(0, 1, 0, 3));

    OrderSummary() {
        root.setBorder(UiTheme.titled("Resumen de la venta"));
        root.add(rows, BorderLayout.NORTH);
        clear();
    }

    JComponent component() {
        return root;
    }

    void clear() {
        rows.removeAll();
        rows.add(UiTheme.mutedLabel(HINT));
        redraw();
    }

    void show(DiscountBreakdown breakdown) {
        rows.removeAll();
        rows.add(row("Subtotal", Formats.money(breakdown.subtotal()), null, false));
        for (AppliedDiscount discount : breakdown.discounts()) {
            rows.add(row(discount.description(), "-" + Formats.money(discount.amount()), UiTheme.SUCCESS, false));
        }
        rows.add(row("Total a pagar", Formats.money(breakdown.total()), null, true));
        redraw();
    }

    private void redraw() {
        rows.revalidate();
        rows.repaint();
    }

    private static JPanel row(String label, String amount, Color amountColor, boolean emphasized) {
        JLabel name = new JLabel(label);
        JLabel value = new JLabel(amount);
        if (amountColor != null) {
            value.setForeground(amountColor);
        }
        if (emphasized) {
            Font bold = name.getFont().deriveFont(Font.BOLD, TOTAL_FONT_SIZE);
            name.setFont(bold);
            value.setFont(bold);
        }
        JPanel line = new JPanel(new BorderLayout(12, 0));
        line.add(name, BorderLayout.CENTER);
        line.add(value, BorderLayout.EAST);
        return line;
    }
}
