package com.ventas.infrastructure.persistence;

import com.ventas.domain.model.Customer;
import com.ventas.domain.model.MembershipType;
import com.ventas.domain.model.Money;
import com.ventas.domain.model.Product;

/** Datos de ejemplo para demostrar el prototipo (incluye un producto con stock bajo y uno agotado). */
public final class SeedData {

    private SeedData() {
    }

    public static void populate(InMemoryDatabase database) {
        seedCustomers(database);
        seedProducts(database);
    }

    private static void seedCustomers(InMemoryDatabase database) {
        database.seedCustomer(new Customer("C-001", "Cliente de mostrador", "mostrador@tienda.test",
                MembershipType.STANDARD));
        database.seedCustomer(new Customer("C-002", "Ana Martínez", "ana.martinez@correo.test",
                MembershipType.PREMIUM));
        database.seedCustomer(new Customer("C-003", "Carlos Pérez", "carlos.perez@correo.test",
                MembershipType.STANDARD));
    }

    private static void seedProducts(InMemoryDatabase database) {
        database.seedProduct(new Product("P-001", "Laptop 14 pulgadas", Money.of("899.99"), 8, 3));
        database.seedProduct(new Product("P-002", "Teclado mecánico", Money.of("59.90"), 25, 5));
        database.seedProduct(new Product("P-003", "Mouse inalámbrico", Money.of("24.50"), 40, 10));
        database.seedProduct(new Product("P-004", "Monitor 24 pulgadas", Money.of("189.00"), 12, 4));
        database.seedProduct(new Product("P-005", "Auriculares Bluetooth", Money.of("79.00"), 3, 5));
        database.seedProduct(new Product("P-006", "Cable HDMI 2 m", Money.of("9.99"), 0, 10));
    }
}
