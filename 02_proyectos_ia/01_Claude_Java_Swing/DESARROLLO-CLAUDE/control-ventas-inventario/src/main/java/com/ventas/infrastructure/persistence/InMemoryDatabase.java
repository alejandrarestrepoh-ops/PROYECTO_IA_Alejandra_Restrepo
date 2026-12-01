package com.ventas.infrastructure.persistence;

import com.ventas.domain.model.Customer;
import com.ventas.domain.model.Product;
import com.ventas.domain.model.Sale;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

/**
 * «Motor de base de datos» en memoria con semántica transaccional.
 *
 * <ul>
 *   <li><b>Aislamiento (serializable):</b> un único candado reentrante y justo protege los datos. Una transacción
 *       lo retiene de principio a fin y las lecturas también lo adquieren, por lo que nadie observa estados
 *       intermedios y la secuencia «leer stock → comprobar → descontar» es indivisible.</li>
 *   <li><b>Atomicidad:</b> antes de ejecutar se captura una instantánea; si el trabajo lanza una excepción se restaura.</li>
 *   <li><b>Sin interbloqueos:</b> al existir un solo candado no hay orden de adquisición que pueda cruzarse.</li>
 * </ul>
 * En un motor relacional el mismo contrato lo cumplen {@code BEGIN/COMMIT/ROLLBACK} y {@code SELECT ... FOR UPDATE}.
 */
public final class InMemoryDatabase {

    private final ReentrantLock lock = new ReentrantLock(true);
    private final Map<String, Product> products = new LinkedHashMap<>();
    private final Map<String, Customer> customers = new LinkedHashMap<>();
    private final List<Sale> sales = new ArrayList<>();
    private long saleSequence;
    private int transactionDepth;

    /** Ejecuta {@code work} de forma atómica y aislada; ante cualquier fallo revierte todos los cambios. */
    public <T> T inTransaction(Supplier<T> work) {
        lock.lock();
        try {
            return runWithRollback(work);
        } finally {
            lock.unlock();
        }
    }

    /** Carga inicial de datos (fixtures); se usa antes de que existan hilos concurrentes. */
    public void seedProduct(Product product) {
        locked(() -> products.put(product.id(), product.copy()));
    }

    public void seedCustomer(Customer customer) {
        locked(() -> customers.put(customer.id(), customer));
    }

    <T> T locked(Supplier<T> action) {
        lock.lock();
        try {
            return action.get();
        } finally {
            lock.unlock();
        }
    }

    /** Defensa en profundidad: toda escritura debe ocurrir dentro de una transacción activa del hilo actual. */
    void requireTransaction() {
        if (!lock.isHeldByCurrentThread() || transactionDepth == 0) {
            throw new IllegalStateException("Las escrituras deben ejecutarse dentro de TransactionManager.execute().");
        }
    }

    String nextSaleId() {
        requireTransaction();
        saleSequence++;
        return String.format("V-%05d", saleSequence);
    }

    Map<String, Product> products() {
        return products;
    }

    Map<String, Customer> customers() {
        return customers;
    }

    List<Sale> sales() {
        return sales;
    }

    private <T> T runWithRollback(Supplier<T> work) {
        Snapshot before = Snapshot.capture(products, sales);
        transactionDepth++;
        try {
            return work.get();
        } catch (RuntimeException | Error failure) {
            restore(before);
            throw failure;
        } finally {
            transactionDepth--;
        }
    }

    private void restore(Snapshot snapshot) {
        products.clear();
        products.putAll(snapshot.products());
        sales.clear();
        sales.addAll(snapshot.sales());
    }

    /** Estado previo a la transacción. Los clientes son inmutables y ninguna transacción los modifica. */
    private record Snapshot(Map<String, Product> products, List<Sale> sales) {

        static Snapshot capture(Map<String, Product> products, List<Sale> sales) {
            Map<String, Product> copy = new LinkedHashMap<>();
            products.forEach((id, product) -> copy.put(id, product.copy()));
            return new Snapshot(copy, new ArrayList<>(sales));
        }
    }
}
