package com.ventas.presentation.swing;

import com.ventas.application.dto.ProductView;
import com.ventas.application.usecase.ListProductsUseCase;
import com.ventas.application.usecase.RestockProductUseCase;
import com.ventas.domain.model.Money;
import com.ventas.domain.model.StockLevel;
import com.ventas.presentation.swing.ListTableModel.Column;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;

/** Pantalla «Inventario»: existencias con alertas de reposición y registro de entradas de mercancía. */
final class InventoryScreen {

    private final ListProductsUseCase listProducts;
    private final RestockProductUseCase restockProduct;

    private final ListTableModel<ProductView> model = new ListTableModel<>(List.of(
            new Column<>("Código", String.class, ProductView::id),
            new Column<>("Producto", String.class, ProductView::name),
            new Column<>("Precio", Money.class, ProductView::price),
            new Column<>("Stock", Integer.class, ProductView::stock),
            new Column<>("Estado", StockLevel.class, ProductView::level)));
    private final JTable table = new JTable(model);
    private final JLabel alert = new JLabel();
    private final JSpinner quantitySpinner = UiTheme.quantitySpinner(10, 100_000);
    private final JPanel root = new JPanel(new BorderLayout(0, 10));

    InventoryScreen(ListProductsUseCase listProducts, RestockProductUseCase restockProduct) {
        this.listProducts = listProducts;
        this.restockProduct = restockProduct;
        UiTheme.styleTable(table, 90, 300, 100, 80, 140);
        table.setAutoCreateRowSorter(true);
        table.setDefaultRenderer(StockLevel.class, new StockLevelRenderer());
        buildLayout();
    }

    JComponent component() {
        return root;
    }

    void refresh() {
        List<ProductView> products = listProducts.execute();
        model.setRows(products);
        long needAttention = products.stream().filter(product -> product.level() != StockLevel.AVAILABLE).count();
        alert.setText(needAttention == 0
                ? "Todos los productos están por encima de su punto de reposición."
                : needAttention + " producto(s) necesitan reposición. Selecciónalos y registra la entrada de mercancía.");
        alert.setForeground(needAttention == 0 ? UiTheme.SUCCESS : UiTheme.WARNING);
    }

    private void buildLayout() {
        root.setBorder(UiTheme.padding(12));
        JButton restockButton = UiTheme.primaryButton("Registrar entrada");
        restockButton.addActionListener(e -> restockSelected());

        JPanel restockRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        restockRow.add(new JLabel("Unidades que llegaron"));
        restockRow.add(quantitySpinner);
        restockRow.add(restockButton);

        JPanel stockBlock = new JPanel(new BorderLayout(0, 8));
        stockBlock.setBorder(UiTheme.titled("Existencias"));
        stockBlock.add(alert, BorderLayout.NORTH);
        stockBlock.add(new JScrollPane(table), BorderLayout.CENTER);
        stockBlock.add(restockRow, BorderLayout.SOUTH);
        root.add(stockBlock, BorderLayout.CENTER);
    }

    private void restockSelected() {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            UiActions.showMessage(root, "Elige un producto", "Selecciona en la tabla el producto que recibió mercancía.");
            return;
        }
        ProductView product = model.rowAt(table.convertRowIndexToModel(viewRow));
        int units = (Integer) quantitySpinner.getValue();
        UiActions.runAsync(() -> restockProduct.execute(product.id(), units), this::onRestocked,
                error -> UiActions.showError(root, error));
    }

    private void onRestocked(ProductView updated) {
        refresh();
        UiActions.showMessage(root, "Entrada registrada",
                "«" + updated.name() + "» ahora tiene " + updated.stock() + " unidades.");
    }
}
