package com.ventas.application.usecase;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ventas.application.dto.ConfirmSaleCommand;
import com.ventas.application.dto.SaleLineRequest;
import com.ventas.application.payment.PaymentDetails;
import com.ventas.application.payment.PaymentProcessor;
import com.ventas.application.port.ProductRepository;
import com.ventas.application.port.SaleRepository;
import com.ventas.domain.discount.DiscountEngine;
import com.ventas.domain.exception.InsufficientStockException;
import com.ventas.domain.exception.PaymentRejectedException;
import com.ventas.domain.model.Customer;
import com.ventas.domain.model.MembershipType;
import com.ventas.domain.model.Money;
import com.ventas.domain.model.Product;
import com.ventas.infrastructure.payment.PayPalPaymentStrategy;
import com.ventas.infrastructure.persistence.InMemoryCustomerRepository;
import com.ventas.infrastructure.persistence.InMemoryDatabase;
import com.ventas.infrastructure.persistence.InMemoryProductRepository;
import com.ventas.infrastructure.persistence.InMemorySaleRepository;
import com.ventas.infrastructure.persistence.InMemoryTransactionManager;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Prueba clave 1: el inventario es seguro ante concurrencia y la transacción revierte los fallos. */
class ConfirmSaleUseCaseTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-03-10T15:00:00Z"), ZoneOffset.UTC);
    private static final Logger APP_LOGGER = Logger.getLogger("com.ventas");
    private static final String PRODUCT_ID = "P-1";
    private static final int INITIAL_STOCK = 10;
    private static final String APPROVED_ACCOUNT = "cliente@correo.com";
    private static final String DECLINED_ACCOUNT = "sin@sinfondos.test";

    private ProductRepository products;
    private SaleRepository sales;
    private ConfirmSaleUseCase useCase;

    @BeforeAll
    static void silenceAuditLog() {
        APP_LOGGER.setLevel(Level.OFF);
    }

    @AfterAll
    static void restoreAuditLog() {
        APP_LOGGER.setLevel(null);
    }

    @BeforeEach
    void setUp() {
        InMemoryDatabase database = new InMemoryDatabase();
        database.seedProduct(new Product(PRODUCT_ID, "Teclado", Money.of("50.00"), INITIAL_STOCK, 2));
        database.seedCustomer(new Customer("C-1", "Ana", "ana@correo.com", MembershipType.STANDARD));
        products = new InMemoryProductRepository(database);
        sales = new InMemorySaleRepository(database);
        useCase = new ConfirmSaleUseCase(products, new InMemoryCustomerRepository(database), sales,
                new InMemoryTransactionManager(database),
                new SalePricingService(new DiscountEngine(List.of(), BigDecimal.ZERO), CLOCK),
                new PaymentProcessor(List.of(new PayPalPaymentStrategy(CLOCK))));
    }

    private static ConfirmSaleCommand purchase(int units, String paypalAccount) {
        return new ConfirmSaleCommand("C-1", List.of(new SaleLineRequest(PRODUCT_ID, units)),
                new PaymentDetails.PayPal(paypalAccount));
    }

    @Test
    @DisplayName("50 compradores simultáneos por 10 unidades: se venden exactamente 10 y el stock jamás es negativo")
    void concurrentPurchasesNeverOversell() throws Exception {
        int buyers = 50;
        ExecutorService pool = Executors.newFixedThreadPool(16);
        CountDownLatch startSignal = new CountDownLatch(1);
        AtomicInteger approved = new AtomicInteger();
        AtomicInteger rejectedForStock = new AtomicInteger();
        List<Future<Object>> tasks = new ArrayList<>();
        try {
            for (int i = 0; i < buyers; i++) {
                tasks.add(pool.submit(() -> {
                    startSignal.await();
                    try {
                        useCase.execute(purchase(1, APPROVED_ACCOUNT));
                        approved.incrementAndGet();
                    } catch (InsufficientStockException e) {
                        rejectedForStock.incrementAndGet();
                    }
                    return null;
                }));
            }
            startSignal.countDown();
            for (Future<Object> task : tasks) {
                task.get(20, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }

        assertEquals(INITIAL_STOCK, approved.get());
        assertEquals(buyers - INITIAL_STOCK, rejectedForStock.get());
        assertEquals(0, products.getById(PRODUCT_ID).stock());
        assertEquals(INITIAL_STOCK, sales.findAllNewestFirst().size());
    }

    @Test
    @DisplayName("Si el pago es rechazado se hace rollback: el stock se restaura y no queda venta registrada")
    void declinedPaymentRollsBackReservedStock() {
        assertThrows(PaymentRejectedException.class, () -> useCase.execute(purchase(3, DECLINED_ACCOUNT)));

        assertEquals(INITIAL_STOCK, products.getById(PRODUCT_ID).stock());
        assertTrue(sales.findAllNewestFirst().isEmpty());
    }

    @Test
    @DisplayName("Pedir más unidades que el stock se rechaza sin alterar el inventario")
    void purchaseAboveStockIsRejectedWithoutChangingInventory() {
        assertThrows(InsufficientStockException.class,
                () -> useCase.execute(purchase(INITIAL_STOCK + 1, APPROVED_ACCOUNT)));

        assertEquals(INITIAL_STOCK, products.getById(PRODUCT_ID).stock());
    }
}
