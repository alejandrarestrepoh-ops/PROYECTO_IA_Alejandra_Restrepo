package com.ventas.presentation.swing;

import com.ventas.domain.model.StockLevel;
import java.awt.Color;
import java.awt.Component;
import javax.swing.JTable;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableCellRenderer;

/** Muestra el nivel de stock como texto con color semántico: verde disponible, ámbar bajo, rojo agotado. */
final class StockLevelRenderer implements TableCellRenderer {

    private final DefaultTableCellRenderer delegate = new DefaultTableCellRenderer();

    @Override
    public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                                                   boolean focused, int row, int column) {
        StockLevel level = (StockLevel) value;
        Component cell = delegate.getTableCellRendererComponent(table, labelOf(level), selected, focused, row, column);
        cell.setForeground(selected ? table.getSelectionForeground() : colorOf(level));
        return cell;
    }

    private static String labelOf(StockLevel level) {
        return switch (level) {
            case AVAILABLE -> "Disponible";
            case LOW -> "Stock bajo";
            case OUT_OF_STOCK -> "Agotado";
        };
    }

    private static Color colorOf(StockLevel level) {
        return switch (level) {
            case AVAILABLE -> UiTheme.SUCCESS;
            case LOW -> UiTheme.WARNING;
            case OUT_OF_STOCK -> UiTheme.DANGER;
        };
    }
}
