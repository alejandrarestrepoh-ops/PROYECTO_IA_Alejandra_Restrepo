package com.ventas.application.usecase;

import com.ventas.application.dto.CustomerView;
import com.ventas.application.port.CustomerRepository;
import java.util.List;

/** CU-05 · Consultar clientes. Solo lectura. */
public final class ListCustomersUseCase {

    private final CustomerRepository customers;

    public ListCustomersUseCase(CustomerRepository customers) {
        this.customers = customers;
    }

    public List<CustomerView> execute() {
        return customers.findAll().stream().map(CustomerView::from).toList();
    }
}
