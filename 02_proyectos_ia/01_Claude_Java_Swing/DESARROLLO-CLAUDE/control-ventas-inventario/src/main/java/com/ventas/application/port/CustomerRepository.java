package com.ventas.application.port;

import com.ventas.domain.exception.EntityNotFoundException;
import com.ventas.domain.model.Customer;
import java.util.List;
import java.util.Optional;

/** Puerto de salida: consulta de clientes. */
public interface CustomerRepository {

    List<Customer> findAll();

    Optional<Customer> findById(String id);

    default Customer getById(String id) {
        return findById(id).orElseThrow(() -> new EntityNotFoundException("Cliente", id));
    }
}
