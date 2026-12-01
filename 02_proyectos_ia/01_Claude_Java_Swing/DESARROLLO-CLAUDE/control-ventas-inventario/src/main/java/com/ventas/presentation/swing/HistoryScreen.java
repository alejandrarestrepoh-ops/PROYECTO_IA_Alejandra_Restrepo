package com.ventas.presentation.swing;

import com.ventas.application.dto.SaleView;
import com.ventas.application.usecase.ListSalesUseCase;
import com.ventas.domain.model.Money;
import com.ventas.presentation.swing.ListTableModel.Column;
import java.awt.BorderLayout;
import java.util.List;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;

/** Pantalla «Historial de ventas»: lista de ventas confirmadas y su comprobante detallado. */
final class HistoryScreen {

    private static final String EMPTY_HISTORY =
            "Aún no hay ventas registradas.\nConfirma una venta en la pestaña «Nueva venta» y aparecerá aquí.";
    private static final String NO_SELECTION = "Selecciona una venta de la tabla para ver su comprobante.";

    private final ListSalesUseCase listSales;
    private final ListTableModel<SaleView> model = new ListTableModel<>(List.of(
            new Column<>("N.º de venta", String.class, SaleView::id),
            new Column<>("Fecha", String.class, sale -> Formats.dateTime(sale.createdAt())),
            new Column<>("Cliente", String.class, SaleView::customerName),
            new Column<>("Pago", String.class, sale -> sale.payment().method().label()),
            new Column<>("Unidades", Integer.class, SaleView::units),
            new Column<>("Total", Money.class, SaleView::total)));
    private final JTable table = new JTable(model);
    private final JTextArea detail = UiActions.receiptArea("");
    private final JPanel root = new JPanel(new BorderLayout());

    HistoryScreen(ListSalesUseCase listSales) {
        this.listSales = listSales;
        UiTheme.styleTable(table, 100, 150, 220, 170, 80, 110);
        table.setAutoCreateRowSorter(true);
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                showDetail();
            }
        });

        JScrollPane listScroll = new JScrollPane(table);
        listScroll.setBorder(UiTheme.titled("Ventas registradas"));
        JScrollPane detailScroll = new JScrollPane(detail);
        detailScroll.setBorder(UiTheme.titled("Comprobante"));
        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, listScroll, detailScroll);
        split.setResizeWeight(0.55);
        split.setBorder(null);
        root.setBorder(UiTheme.padding(12));
        root.add(split, BorderLayout.CENTER);
    }

    JComponent component() {
        return root;
    }

    void refresh() {
        model.setRows(listSales.execute());
        showDetail();
    }

    private void showDetail() {
        int viewRow = table.getSelectedRow();
        if (viewRow >= 0) {
            detail.setText(Formats.receipt(model.rowAt(table.convertRowIndexToModel(viewRow))));
        } else {
            detail.setText(model.getRowCount() == 0 ? EMPTY_HISTORY : NO_SELECTION);
        }
        detail.setCaretPosition(0);
    }
}
