package com.ventas.infrastructure.persistence;

import com.ventas.application.port.ProductRepository;
import com.ventas.domain.model.Product;
import java.util.List;
import java.util.Optional;

/** Adaptador del puerto ProductRepository. Entrega y recibe copias para que {@code save} sea el único punto de escritura. */
public final class InMemoryProductRepository implements ProductRepository {

    private final InMemoryDatabase database;

    public InMemoryProductRepository(InMemoryDatabase database) {
        this.database = database;
    }

    @Override
    public List<Product> findAll() {
        return database.locked(() -> database.products().values().stream().map(Product::copy).toList());
    }

    @Override
    public Optional<Product> findById(String id) {
        return database.locked(() -> Optional.ofNullable(database.products().get(id)).map(Product::copy));
    }

    @Override
    public Optional<Product> findByIdForUpdate(String id) {
        database.requireTransaction();
        return findById(id);
    }

    @Override
    public void save(Product product) {
        database.requireTransaction();
        database.products().put(product.id(), product.copy());
    }
}
