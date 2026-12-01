package com.ventas.application.usecase;

import com.ventas.application.dto.ConfirmSaleCommand;
import com.ventas.application.dto.SaleLineRequest;
import com.ventas.application.dto.SaleView;
import com.ventas.application.payment.PaymentProcessor;
import com.ventas.application.port.CustomerRepository;
import com.ventas.application.port.ProductRepository;
import com.ventas.application.port.SaleRepository;
import com.ventas.application.port.TransactionManager;
import com.ventas.domain.exception.DomainException;
import com.ventas.domain.model.Customer;
import com.ventas.domain.model.DiscountBreakdown;
import com.ventas.domain.model.Payment;
import com.ventas.domain.model.Product;
import com.ventas.domain.model.Sale;
import com.ventas.domain.model.SaleItem;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * CU-01 · Confirmar venta.
 *
 * <p><b>Garantía de inventario seguro.</b> Todo el flujo (leer stock con bloqueo → descontar → valorar → cobrar →
 * registrar) se ejecuta dentro de UNA transacción atómica y aislada. La comprobación «¿hay stock?» y el descuento
 * ocurren sin que otra venta pueda intercalarse (no hay condición de carrera «check-then-act»), y la entidad
 * {@link Product} rechaza cualquier descuento mayor al saldo, por lo que el stock jamás puede quedar negativo.
 */
public final class ConfirmSaleUseCase {

    private static final Logger LOG = Logger.getLogger(ConfirmSaleUseCase.class.getName());

    private final ProductRepository products;
    private final CustomerRepository customers;
    private final SaleRepository sales;
    private final TransactionManager transactions;
    private final SalePricingService pricing;
    private final PaymentProcessor payments;

    public ConfirmSaleUseCase(ProductRepository products, CustomerRepository customers, SaleRepository sales,
                              TransactionManager transactions, SalePricingService pricing,
                              PaymentProcessor payments) {
        this.products = products;
        this.customers = customers;
        this.sales = sales;
        this.transactions = transactions;
        this.pricing = pricing;
        this.payments = payments;
    }

    /**
     * Confirma una venta de forma atómica.
     *
     * <p><b>Precondiciones</b>
     * <ul>
     *   <li>El cliente indicado existe.</li>
     *   <li>El comando trae al menos una línea y cada cantidad es mayor que cero (lo valida el propio comando).</li>
     *   <li>Cada producto existe y, AL MOMENTO DE CONFIRMAR, tiene stock mayor o igual a la cantidad pedida.</li>
     *   <li>Los datos de pago corresponden a un método disponible y son válidos.</li>
     * </ul>
     *
     * <p><b>Postcondiciones (éxito)</b>
     * <ul>
     *   <li>El stock de cada producto disminuyó exactamente en la cantidad vendida y es ≥ 0.</li>
     *   <li>Existe una venta persistida con sus líneas, descuentos aplicados y pago aprobado.</li>
     *   <li>El total cobrado es el subtotal menos los descuentos acumulados (con tope).</li>
     * </ul>
     *
     * <p><b>Postcondiciones (fallo)</b>: no cambió nada (rollback): ni stock, ni ventas, ni cobros registrados.
     *
     * <p><b>Excepciones</b>
     * <ul>
     *   <li>{@code EntityNotFoundException}: cliente o producto inexistente → rollback.</li>
     *   <li>{@code InsufficientStockException}: stock insuficiente (también ante ventas concurrentes) → rollback.</li>
     *   <li>{@code PaymentRejectedException}: datos inválidos o cobro rechazado → rollback; el stock reservado se
     *       restaura porque la reserva y el cobro comparten la misma transacción.</li>
     *   <li>{@code ValidationException}: invariante de dominio violada → rollback.</li>
     *   <li>Cualquier otra {@code RuntimeException}: se registra con nivel SEVERE y se relanza tras el rollback.</li>
     * </ul>
     *
     * <p><b>Nota de diseño:</b> con una pasarela de pago real, el cobro externo no es revertible por rollback de
     * base de datos; allí se aplica el patrón «autorizar → confirmar → capturar» (saga) o una compensación.
     */
    public SaleView execute(ConfirmSaleCommand command) {
        LOG.log(Level.INFO, "Venta iniciada: cliente={0}, líneas={1}, pago={2}",
                new Object[] {command.customerId(), command.lines().size(), command.payment().method()});
        try {
            Sale sale = transactions.execute(() -> registerSale(command));
            LOG.log(Level.INFO, "VENTA CONFIRMADA: id={0}, total={1}, pago={2}, ref={3}",
                    new Object[] {sale.id(), sale.pricing().total(), sale.payment().method(),
                        sale.payment().reference()});
            return SaleView.from(sale);
        } catch (DomainException ex) {
            LOG.log(Level.WARNING, "Venta RECHAZADA (rollback aplicado): {0}", ex.getMessage());
            throw ex;
        } catch (RuntimeException ex) {
            LOG.log(Level.SEVERE, "Error inesperado al confirmar la venta (rollback aplicado)", ex);
            throw ex;
        }
    }

    private Sale registerSale(ConfirmSaleCommand command) {
        Customer customer = customers.getById(command.customerId());
        List<SaleItem> items = reserveStock(command.lines());
        DiscountBreakdown breakdown = pricing.price(customer, items);
        Payment payment = payments.process(breakdown.total(), command.payment());
        Sale sale = new Sale(sales.nextId(), payment.processedAt(), customer, items, breakdown, payment);
        sales.save(sale);
        return sale;
    }

    private List<SaleItem> reserveStock(List<SaleLineRequest> lines) {
        List<SaleItem> items = new ArrayList<>();
        for (SaleLineRequest line : lines) {
            Product product = products.getByIdForUpdate(line.productId());
            product.decreaseStock(line.quantity());
            products.save(product);
            items.add(SaleItem.of(product, line.quantity()));
            LOG.log(Level.FINE, "Stock reservado: producto={0}, cantidad={1}, restante={2}",
                    new Object[] {product.id(), line.quantity(), product.stock()});
        }
        return items;
    }
}
