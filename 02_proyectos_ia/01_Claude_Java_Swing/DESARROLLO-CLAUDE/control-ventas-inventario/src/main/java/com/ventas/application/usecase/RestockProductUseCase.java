package com.ventas.application.usecase;

import com.ventas.application.dto.ProductView;
import com.ventas.application.port.ProductRepository;
import com.ventas.application.port.TransactionManager;
import com.ventas.domain.exception.DomainException;
import com.ventas.domain.model.Product;
import java.util.logging.Level;
import java.util.logging.Logger;

/** CU-03 · Registrar entrada de mercancía (reabastecer inventario). */
public final class RestockProductUseCase {

    private static final Logger LOG = Logger.getLogger(RestockProductUseCase.class.getName());

    private final ProductRepository products;
    private final TransactionManager transactions;

    public RestockProductUseCase(ProductRepository products, TransactionManager transactions) {
        this.products = products;
        this.transactions = transactions;
    }

    /**
     * <p><b>Precondiciones</b>: el producto existe; {@code quantity > 0}; el stock resultante no supera la
     * capacidad máxima.
     * <p><b>Postcondición</b>: el stock aumentó exactamente en {@code quantity}; si algo falla, no cambia nada.
     * <p><b>Excepciones</b>: {@code EntityNotFoundException} (producto inexistente) y {@code ValidationException}
     * (cantidad inválida o capacidad excedida); ambas se registran en el log y se relanzan tras el rollback.
     */
    public ProductView execute(String productId, int quantity) {
        try {
            Product updated = transactions.execute(() -> increase(productId, quantity));
            LOG.log(Level.INFO, "ENTRADA DE STOCK: producto={0}, cantidad={1}, stock actual={2}",
                    new Object[] {updated.id(), quantity, updated.stock()});
            return ProductView.from(updated);
        } catch (DomainException ex) {
            LOG.log(Level.WARNING, "Entrada de stock RECHAZADA: {0}", ex.getMessage());
            throw ex;
        }
    }

    private Product increase(String productId, int quantity) {
        Product product = products.getByIdForUpdate(productId);
        product.increaseStock(quantity);
        products.save(product);
        return product;
    }
}
