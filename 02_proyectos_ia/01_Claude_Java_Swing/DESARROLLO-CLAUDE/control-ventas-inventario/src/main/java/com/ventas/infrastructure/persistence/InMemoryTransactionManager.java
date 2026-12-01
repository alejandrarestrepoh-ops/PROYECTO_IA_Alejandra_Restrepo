package com.ventas.infrastructure.persistence;

import com.ventas.application.port.TransactionManager;
import java.util.function.Supplier;

/** Adaptador del puerto TransactionManager sobre el motor en memoria. */
public final class InMemoryTransactionManager implements TransactionManager {

    private final InMemoryDatabase database;

    public InMemoryTransactionManager(InMemoryDatabase database) {
        this.database = database;
    }

    @Override
    public <T> T execute(Supplier<T> work) {
        return database.inTransaction(work);
    }
}
