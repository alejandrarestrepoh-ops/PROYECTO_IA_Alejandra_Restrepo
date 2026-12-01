package com.ventas.presentation.swing;

import com.ventas.application.usecase.ConfirmSaleUseCase;
import com.ventas.application.usecase.ListCustomersUseCase;
import com.ventas.application.usecase.ListProductsUseCase;
import com.ventas.application.usecase.ListSalesUseCase;
import com.ventas.application.usecase.QuoteSaleUseCase;
import com.ventas.application.usecase.RestockProductUseCase;
import java.awt.Dimension;
import java.util.List;
import javax.swing.JFrame;
import javax.swing.JTabbedPane;
import javax.swing.WindowConstants;

/**
 * Ventana principal con tres pestañas. Única clase pública de la capa de presentación: recibe los casos de uso
 * ya construidos (inyección de dependencias desde la raíz de composición) y no conoce la infraestructura.
 */
public final class MainWindow {

    private final JFrame frame = new JFrame("Control de ventas e inventario");

    private MainWindow(SaleScreen sale, InventoryScreen inventory, HistoryScreen history) {
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Nueva venta", sale.component());
        tabs.addTab("Inventario", inventory.component());
        tabs.addTab("Historial de ventas", history.component());

        List<Runnable> refreshers = List.of(sale::refresh, inventory::refresh, history::refresh);
        tabs.addChangeListener(e -> refreshers.get(tabs.getSelectedIndex()).run());
        refreshers.forEach(Runnable::run);

        frame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        frame.add(tabs);
        frame.setMinimumSize(new Dimension(1000, 700));
        frame.setSize(1200, 800);
        frame.setLocationRelativeTo(null);
    }

    /** Debe invocarse en el hilo de eventos de Swing. */
    public static void open(ListProductsUseCase listProducts, ListCustomersUseCase listCustomers,
                            QuoteSaleUseCase quoteSale, ConfirmSaleUseCase confirmSale,
                            RestockProductUseCase restockProduct, ListSalesUseCase listSales) {
        UiTheme.install();
        MainWindow window = new MainWindow(
                new SaleScreen(listProducts, listCustomers, quoteSale, confirmSale),
                new InventoryScreen(listProducts, restockProduct),
                new HistoryScreen(listSales));
        window.frame.setVisible(true);
    }
}
