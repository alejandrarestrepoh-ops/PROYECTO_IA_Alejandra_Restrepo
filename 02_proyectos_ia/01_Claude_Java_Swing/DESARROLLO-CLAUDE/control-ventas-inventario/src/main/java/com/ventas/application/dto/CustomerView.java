package com.ventas.application.dto;

import com.ventas.domain.model.Customer;
import com.ventas.domain.model.MembershipType;

/** Vista de solo lectura de un cliente. */
public record CustomerView(String id, String name, MembershipType membership) {

    public static CustomerView from(Customer customer) {
        return new CustomerView(customer.id(), customer.name(), customer.membership());
    }
}
