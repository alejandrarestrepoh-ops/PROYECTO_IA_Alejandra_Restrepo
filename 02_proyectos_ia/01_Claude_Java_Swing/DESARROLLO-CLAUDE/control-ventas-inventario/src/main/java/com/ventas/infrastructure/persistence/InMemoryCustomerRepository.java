package com.ventas.infrastructure.persistence;

import com.ventas.application.port.CustomerRepository;
import com.ventas.domain.model.Customer;
import java.util.List;
import java.util.Optional;

/** Adaptador del puerto CustomerRepository (solo lectura en este prototipo). */
public final class InMemoryCustomerRepository implements CustomerRepository {

    private final InMemoryDatabase database;

    public InMemoryCustomerRepository(InMemoryDatabase database) {
        this.database = database;
    }

    @Override
    public List<Customer> findAll() {
        return database.locked(() -> List.copyOf(database.customers().values()));
    }

    @Override
    public Optional<Customer> findById(String id) {
        return database.locked(() -> Optional.ofNullable(database.customers().get(id)));
    }
}
