package com.ventas;

import com.ventas.application.payment.PaymentProcessor;
import com.ventas.application.payment.PaymentStrategy;
import com.ventas.application.port.CustomerRepository;
import com.ventas.application.port.ProductRepository;
import com.ventas.application.port.SaleRepository;
import com.ventas.application.port.TransactionManager;
import com.ventas.application.usecase.ConfirmSaleUseCase;
import com.ventas.application.usecase.ListCustomersUseCase;
import com.ventas.application.usecase.ListProductsUseCase;
import com.ventas.application.usecase.ListSalesUseCase;
import com.ventas.application.usecase.QuoteSaleUseCase;
import com.ventas.application.usecase.RestockProductUseCase;
import com.ventas.application.usecase.SalePricingService;
import com.ventas.domain.discount.DiscountEngine;
import com.ventas.domain.discount.PremiumMembershipRule;
import com.ventas.domain.discount.SpecialDateRule;
import com.ventas.domain.discount.VolumeDiscountRule;
import com.ventas.infrastructure.logging.LoggingConfigurator;
import com.ventas.infrastructure.payment.BankTransferPaymentStrategy;
import com.ventas.infrastructure.payment.CardPaymentStrategy;
import com.ventas.infrastructure.payment.PayPalPaymentStrategy;
import com.ventas.infrastructure.persistence.InMemoryCustomerRepository;
import com.ventas.infrastructure.persistence.InMemoryDatabase;
import com.ventas.infrastructure.persistence.InMemoryProductRepository;
import com.ventas.infrastructure.persistence.InMemorySaleRepository;
import com.ventas.infrastructure.persistence.InMemoryTransactionManager;
import com.ventas.infrastructure.persistence.SeedData;
import com.ventas.presentation.swing.MainWindow;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.MonthDay;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import javax.swing.SwingUtilities;

/**
 * Raíz de composición: el ÚNICO lugar que conoce todas las capas. Instancia los adaptadores concretos y los
 * inyecta en los casos de uso, de modo que dominio y aplicación nunca dependen de la infraestructura.
 *
 * <p>Modo demostración: {@code -Dventas.fecha=2026-12-24} fija la fecha del sistema para ver descuentos de fecha especial.
 */
public final class Main {

    private static final String DEMO_DATE_PROPERTY = "ventas.fecha";

    private Main() {
    }

    public static void main(String[] args) {
        LoggingConfigurator.configure();
        Clock clock = resolveClock();

        InMemoryDatabase database = new InMemoryDatabase();
        SeedData.populate(database);
        ProductRepository products = new InMemoryProductRepository(database);
        CustomerRepository customers = new InMemoryCustomerRepository(database);
        SaleRepository sales = new InMemorySaleRepository(database);
        TransactionManager transactions = new InMemoryTransactionManager(database);

        SalePricingService pricing = new SalePricingService(buildDiscountEngine(), clock);
        PaymentProcessor payments = new PaymentProcessor(buildPaymentStrategies(clock));

        SwingUtilities.invokeLater(() -> MainWindow.open(
                new ListProductsUseCase(products),
                new ListCustomersUseCase(customers),
                new QuoteSaleUseCase(products, customers, pricing),
                new ConfirmSaleUseCase(products, customers, sales, transactions, pricing, payments),
                new RestockProductUseCase(products, transactions),
                new ListSalesUseCase(sales)));
    }

    private static DiscountEngine buildDiscountEngine() {
        return new DiscountEngine(List.of(
                new VolumeDiscountRule(Map.of(5, new BigDecimal("5"), 10, new BigDecimal("10"))),
                new PremiumMembershipRule(new BigDecimal("8")),
                new SpecialDateRule(specialDates(), new BigDecimal("5"))),
                new BigDecimal("30"));
    }

    private static Map<MonthDay, String> specialDates() {
        return Map.of(
                MonthDay.of(1, 1), "Año Nuevo",
                MonthDay.of(2, 14), "San Valentín",
                MonthDay.of(11, 11), "Día 11.11",
                MonthDay.of(12, 24), "Nochebuena",
                MonthDay.of(12, 25), "Navidad");
    }

    private static List<PaymentStrategy> buildPaymentStrategies(Clock clock) {
        return List.of(new CardPaymentStrategy(clock), new PayPalPaymentStrategy(clock),
                new BankTransferPaymentStrategy(clock));
    }

    private static Clock resolveClock() {
        String forcedDate = System.getProperty(DEMO_DATE_PROPERTY);
        if (forcedDate == null) {
            return Clock.systemDefaultZone();
        }
        ZoneId zone = ZoneId.systemDefault();
        return Clock.fixed(LocalDate.parse(forcedDate).atTime(10, 0).atZone(zone).toInstant(), zone);
    }
}
