package com.ventas.application.port;

import com.ventas.domain.exception.EntityNotFoundException;
import com.ventas.domain.model.Product;
import java.util.List;
import java.util.Optional;

/** Puerto de salida: persistencia de productos. Los adaptadores devuelven copias, nunca instancias compartidas. */
public interface ProductRepository {

    List<Product> findAll();

    Optional<Product> findById(String id);

    /**
     * Lectura con bloqueo (equivale a {@code SELECT ... FOR UPDATE}).
     * Debe invocarse dentro de {@link TransactionManager#execute}.
     */
    Optional<Product> findByIdForUpdate(String id);

    /** Inserta o actualiza. Debe invocarse dentro de una transacción. */
    void save(Product product);

    default Product getById(String id) {
        return findById(id).orElseThrow(() -> new EntityNotFoundException("Producto", id));
    }

    default Product getByIdForUpdate(String id) {
        return findByIdForUpdate(id).orElseThrow(() -> new EntityNotFoundException("Producto", id));
    }
}
