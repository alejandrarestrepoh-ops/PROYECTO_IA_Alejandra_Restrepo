package com.ventas.infrastructure.persistence;

import com.ventas.application.port.SaleRepository;
import com.ventas.domain.model.Sale;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Adaptador del puerto SaleRepository. */
public final class InMemorySaleRepository implements SaleRepository {

    private final InMemoryDatabase database;

    public InMemorySaleRepository(InMemoryDatabase database) {
        this.database = database;
    }

    @Override
    public String nextId() {
        return database.nextSaleId();
    }

    @Override
    public void save(Sale sale) {
        database.requireTransaction();
        database.sales().add(sale);
    }

    @Override
    public List<Sale> findAllNewestFirst() {
        return database.locked(() -> {
            List<Sale> newestFirst = new ArrayList<>(database.sales());
            Collections.reverse(newestFirst);
            return newestFirst;
        });
    }
}
