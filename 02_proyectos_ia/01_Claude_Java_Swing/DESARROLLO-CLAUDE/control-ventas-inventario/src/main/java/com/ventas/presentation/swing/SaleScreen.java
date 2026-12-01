package com.ventas.presentation.swing;

import com.ventas.application.dto.ConfirmSaleCommand;
import com.ventas.application.dto.CustomerView;
import com.ventas.application.dto.ProductView;
import com.ventas.application.dto.SaleLineRequest;
import com.ventas.application.dto.SaleView;
import com.ventas.application.usecase.ConfirmSaleUseCase;
import com.ventas.application.usecase.ListCustomersUseCase;
import com.ventas.application.usecase.ListProductsUseCase;
import com.ventas.application.usecase.QuoteSaleUseCase;
import com.ventas.domain.exception.DomainException;
import com.ventas.domain.exception.ValidationException;
import com.ventas.domain.model.MembershipType;
import com.ventas.domain.model.Money;
import com.ventas.domain.model.StockLevel;
import com.ventas.presentation.swing.ListTableModel.Column;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.RowFilter;
import javax.swing.table.TableRowSorter;

/**
 * Pantalla «Nueva venta»: 1) elegir productos, 2) revisar el carrito con descuentos en vivo y pagar.
 * Solo habla con casos de uso y DTOs; nunca toca entidades ni repositorios.
 */
final class SaleScreen {

    /** Línea del carrito: producto elegido y cantidad acumulada. */
    private record CartLine(ProductView product, int quantity) {
        Money subtotal() {
            return product.price().times(quantity);
        }
    }

    private final ListProductsUseCase listProducts;
    private final QuoteSaleUseCase quoteSale;
    private final ConfirmSaleUseCase confirmSale;

    private final Map<String, CartLine> cart = new LinkedHashMap<>();
    private final ListTableModel<ProductView> catalogModel = new ListTableModel<>(List.of(
            new Column<>("Producto", String.class, ProductView::name),
            new Column<>("Precio", Money.class, ProductView::price),
            new Column<>("Disponible", Integer.class, ProductView::stock),
            new Column<>("Estado", StockLevel.class, ProductView::level)));
    private final ListTableModel<CartLine> cartModel = new ListTableModel<>(List.of(
            new Column<>("Producto", String.class, line -> line.product().name()),
            new Column<>("Cant.", Integer.class, CartLine::quantity),
            new Column<>("Precio", Money.class, line -> line.product().price()),
            new Column<>("Subtotal", Money.class, CartLine::subtotal)));

    private final JTable catalogTable = new JTable(catalogModel);
    private final JTable cartTable = new JTable(cartModel);
    private final TableRowSorter<ListTableModel<ProductView>> catalogSorter = new TableRowSorter<>(catalogModel);
    private final JTextField searchField = new JTextField();
    private final JSpinner quantitySpinner = UiTheme.quantitySpinner(1, 999);
    private final JComboBox<CustomerView> customerCombo = new JComboBox<>();
    private final OrderSummary summary = new OrderSummary();
    private final PaymentForm paymentForm = new PaymentForm();
    private final JButton confirmButton = UiTheme.primaryButton("Confirmar venta");
    private final JPanel root = new JPanel(new BorderLayout());

    SaleScreen(ListProductsUseCase listProducts, ListCustomersUseCase listCustomers,
               QuoteSaleUseCase quoteSale, ConfirmSaleUseCase confirmSale) {
        this.listProducts = listProducts;
        this.quoteSale = quoteSale;
        this.confirmSale = confirmSale;
        UiTheme.styleTable(catalogTable, 210, 80, 85, 95);
        catalogTable.setDefaultRenderer(StockLevel.class, new StockLevelRenderer());
        UiTheme.styleTable(cartTable, 220, 50, 90, 90);
        catalogTable.setRowSorter(catalogSorter);
        catalogTable.setToolTipText("Doble clic para agregar al carrito");
        loadCustomers(listCustomers);
        buildLayout();
        wireEvents();
        confirmButton.setEnabled(false);
    }

    JComponent component() {
        return root;
    }

    /** Recarga existencias y recalcula el resumen (se invoca al abrir la pestaña y tras cada venta). */
    void refresh() {
        catalogModel.setRows(listProducts.execute());
        refreshQuote();
    }

    private void loadCustomers(ListCustomersUseCase listCustomers) {
        customerCombo.setModel(new DefaultComboBoxModel<>(listCustomers.execute().toArray(new CustomerView[0])));
        UiTheme.setLabeler(customerCombo, SaleScreen::customerLabel);
    }

    private static String customerLabel(CustomerView customer) {
        return customer.membership() == MembershipType.PREMIUM ? customer.name() + " (Premium)" : customer.name();
    }

    private void buildLayout() {
        root.setBorder(UiTheme.padding(12));
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, buildCatalogSide(), buildCheckoutSide());
        split.setResizeWeight(0.45);
        split.setBorder(null);
        root.add(split, BorderLayout.CENTER);
    }

    private JComponent buildCatalogSide() {
        JPanel searchRow = new JPanel(new BorderLayout(8, 0));
        searchRow.add(new JLabel("Buscar producto"), BorderLayout.WEST);
        searchRow.add(searchField, BorderLayout.CENTER);

        JButton addButton = UiTheme.primaryButton("Agregar al carrito");
        addButton.addActionListener(e -> addSelectedToCart());
        JPanel addRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        addRow.add(new JLabel("Cantidad"));
        addRow.add(quantitySpinner);
        addRow.add(addButton);

        JPanel side = new JPanel(new BorderLayout(0, 8));
        side.setBorder(UiTheme.titled("1. Elige los productos"));
        side.add(searchRow, BorderLayout.NORTH);
        side.add(new JScrollPane(catalogTable), BorderLayout.CENTER);
        side.add(addRow, BorderLayout.SOUTH);
        return side;
    }

    private JComponent buildCheckoutSide() {
        JPanel customerRow = new JPanel(new BorderLayout(8, 0));
        customerRow.add(new JLabel("Cliente"), BorderLayout.WEST);
        customerRow.add(customerCombo, BorderLayout.CENTER);

        JButton removeButton = new JButton("Quitar seleccionado");
        removeButton.addActionListener(e -> removeSelectedFromCart());
        JButton clearButton = new JButton("Vaciar carrito");
        clearButton.addActionListener(e -> clearCart());
        JPanel cartButtons = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        cartButtons.add(removeButton);
        cartButtons.add(clearButton);

        JPanel cartBlock = new JPanel(new BorderLayout(0, 6));
        cartBlock.add(new JScrollPane(cartTable), BorderLayout.CENTER);
        cartBlock.add(cartButtons, BorderLayout.SOUTH);

        JPanel confirmRow = new JPanel(new BorderLayout());
        confirmRow.add(confirmButton, BorderLayout.CENTER);
        JPanel payBlock = new JPanel();
        payBlock.setLayout(new BoxLayout(payBlock, BoxLayout.Y_AXIS));
        payBlock.add(summary.component());
        payBlock.add(Box.createVerticalStrut(8));
        payBlock.add(paymentForm.component());
        payBlock.add(Box.createVerticalStrut(8));
        payBlock.add(confirmRow);

        JPanel side = new JPanel(new BorderLayout(0, 8));
        side.setBorder(UiTheme.titled("2. Revisa el carrito y paga"));
        side.add(customerRow, BorderLayout.NORTH);
        side.add(cartBlock, BorderLayout.CENTER);
        side.add(payBlock, BorderLayout.SOUTH);
        return side;
    }

    private void wireEvents() {
        UiTheme.onTextChange(searchField, this::applyCatalogFilter);
        customerCombo.addActionListener(e -> refreshQuote());
        confirmButton.addActionListener(e -> submitSale());
        catalogTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    addSelectedToCart();
                }
            }
        });
    }

    private void applyCatalogFilter() {
        String text = searchField.getText().trim();
        catalogSorter.setRowFilter(text.isEmpty() ? null : RowFilter.regexFilter("(?i)" + Pattern.quote(text), 0));
    }

    private void addSelectedToCart() {
        int viewRow = catalogTable.getSelectedRow();
        if (viewRow < 0) {
            UiActions.showMessage(root, "Elige un producto", "Selecciona un producto de la lista para agregarlo al carrito.");
            return;
        }
        ProductView product = catalogModel.rowAt(catalogTable.convertRowIndexToModel(viewRow));
        int quantity = (Integer) quantitySpinner.getValue();
        int inCart = quantityInCart(product.id());
        if (inCart + quantity > product.stock()) {
            UiActions.showMessage(root, "Sin existencias suficientes", shortageMessage(product, inCart));
            return;
        }
        cart.merge(product.id(), new CartLine(product, quantity),
                (current, added) -> new CartLine(current.product(), current.quantity() + added.quantity()));
        quantitySpinner.setValue(1);
        refreshCart();
    }

    private int quantityInCart(String productId) {
        CartLine line = cart.get(productId);
        return line == null ? 0 : line.quantity();
    }

    private static String shortageMessage(ProductView product, int inCart) {
        if (product.stock() == 0) {
            return "«" + product.name() + "» está agotado. Puedes reabastecerlo desde la pestaña Inventario.";
        }
        return String.format("«%s» tiene %d unidades disponibles y ya hay %d en tu carrito. Reduce la cantidad.",
                product.name(), product.stock(), inCart);
    }

    private void removeSelectedFromCart() {
        int row = cartTable.getSelectedRow();
        if (row >= 0) {
            cart.remove(cartModel.rowAt(row).product().id());
            refreshCart();
        }
    }

    private void clearCart() {
        cart.clear();
        refreshCart();
    }

    private void refreshCart() {
        cartModel.setRows(List.copyOf(cart.values()));
        confirmButton.setEnabled(!cart.isEmpty());
        refreshQuote();
    }

    private void refreshQuote() {
        CustomerView customer = (CustomerView) customerCombo.getSelectedItem();
        if (customer == null || cart.isEmpty()) {
            summary.clear();
            return;
        }
        try {
            summary.show(quoteSale.execute(customer.id(), toRequests()));
        } catch (DomainException ex) {
            UiActions.showError(root, ex);
        }
    }

    private List<SaleLineRequest> toRequests() {
        return cart.values().stream().map(line -> new SaleLineRequest(line.product().id(), line.quantity())).toList();
    }

    private void submitSale() {
        try {
            ConfirmSaleCommand command = buildCommand();
            setProcessing(true);
            UiActions.runAsync(() -> confirmSale.execute(command), this::onSaleConfirmed, this::onSaleFailed);
        } catch (ValidationException ex) {
            UiActions.showError(root, ex);
        }
    }

    private ConfirmSaleCommand buildCommand() {
        CustomerView customer = (CustomerView) customerCombo.getSelectedItem();
        if (customer == null) {
            throw new ValidationException("Selecciona un cliente para registrar la venta.");
        }
        return new ConfirmSaleCommand(customer.id(), toRequests(), paymentForm.buildDetails());
    }

    private void setProcessing(boolean processing) {
        confirmButton.setEnabled(!processing && !cart.isEmpty());
        confirmButton.setText(processing ? "Procesando pago…" : "Confirmar venta");
    }

    private void onSaleConfirmed(SaleView sale) {
        cart.clear();
        paymentForm.clear();
        setProcessing(false);
        refreshCart();
        refresh();
        UiActions.showReceipt(root, "Venta confirmada", Formats.receipt(sale));
    }

    private void onSaleFailed(Throwable error) {
        setProcessing(false);
        refresh();
        UiActions.showError(root, error);
    }
}
