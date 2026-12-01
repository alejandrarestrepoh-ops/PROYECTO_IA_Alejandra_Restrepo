package com.ventas.application.usecase;

import com.ventas.application.dto.SaleLineRequest;
import com.ventas.application.port.CustomerRepository;
import com.ventas.application.port.ProductRepository;
import com.ventas.domain.model.Customer;
import com.ventas.domain.model.DiscountBreakdown;
import com.ventas.domain.model.SaleItem;
import java.util.List;

/** CU-02 · Cotizar venta: muestra el total y los descuentos antes de pagar, sin modificar nada. */
public final class QuoteSaleUseCase {

    private final ProductRepository products;
    private final CustomerRepository customers;
    private final SalePricingService pricing;

    public QuoteSaleUseCase(ProductRepository products, CustomerRepository customers, SalePricingService pricing) {
        this.products = products;
        this.customers = customers;
        this.pricing = pricing;
    }

    /**
     * Precondiciones: el cliente y cada producto existen. Postcondición: ningún dato fue modificado (solo lectura).
     *
     * @throws com.ventas.domain.exception.EntityNotFoundException si el cliente o un producto no existe
     */
    public DiscountBreakdown execute(String customerId, List<SaleLineRequest> lines) {
        Customer customer = customers.getById(customerId);
        List<SaleItem> items = lines.stream()
                .map(line -> SaleItem.of(products.getById(line.productId()), line.quantity()))
                .toList();
        return pricing.price(customer, items);
    }
}
