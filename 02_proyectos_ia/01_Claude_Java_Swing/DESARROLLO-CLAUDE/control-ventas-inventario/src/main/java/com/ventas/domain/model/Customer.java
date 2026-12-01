package com.ventas.domain.model;

import java.util.Objects;

/** Cliente (tabla CLIENTE del modelo ER). Inmutable. */
public record Customer(String id, String name, String email, MembershipType membership) {

    public Customer {
        Require.text(id, "el identificador del cliente");
        Require.text(name, "el nombre del cliente");
        Objects.requireNonNull(membership, "membership");
    }

    public boolean isPremium() {
        return membership == MembershipType.PREMIUM;
    }
}
