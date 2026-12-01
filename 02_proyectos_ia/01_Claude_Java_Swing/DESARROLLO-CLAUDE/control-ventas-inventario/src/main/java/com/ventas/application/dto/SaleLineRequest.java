package com.ventas.application.dto;

import com.ventas.domain.exception.ValidationException;

/** Línea solicitada por la interfaz: producto y cantidad. */
public record SaleLineRequest(String productId, int quantity) {

    public SaleLineRequest {
        if (quantity <= 0) {
            throw new ValidationException("La cantidad debe ser mayor que cero.");
        }
    }
}
