package com.ventas.presentation.swing;

import java.util.List;
import java.util.function.Function;
import javax.swing.table.AbstractTableModel;

/** Modelo de tabla genérico de solo lectura: cada columna define título, tipo (para ordenar) y extractor. */
final class ListTableModel<T> extends AbstractTableModel {

    private static final long serialVersionUID = 1L;

    /** Definición de una columna de la tabla. */
    record Column<R>(String title, Class<?> type, Function<R, Object> value) {
    }

    private final transient List<Column<T>> columns;
    private transient List<T> rows = List.of();

    ListTableModel(List<Column<T>> columns) {
        this.columns = List.copyOf(columns);
    }

    void setRows(List<T> newRows) {
        rows = List.copyOf(newRows);
        fireTableDataChanged();
    }

    T rowAt(int modelRow) {
        return rows.get(modelRow);
    }

    @Override
    public int getRowCount() {
        return rows.size();
    }

    @Override
    public int getColumnCount() {
        return columns.size();
    }

    @Override
    public String getColumnName(int column) {
        return columns.get(column).title();
    }

    @Override
    public Class<?> getColumnClass(int column) {
        return columns.get(column).type();
    }

    @Override
    public Object getValueAt(int row, int column) {
        return columns.get(column).value().apply(rows.get(row));
    }
}
