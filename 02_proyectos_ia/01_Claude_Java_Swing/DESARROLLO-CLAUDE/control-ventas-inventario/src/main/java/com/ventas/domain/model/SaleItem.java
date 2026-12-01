package com.ventas.domain.model;

import com.ventas.domain.exception.ValidationException;

/** Línea de una venta (tabla DETALLE_VENTA). Guarda el precio vigente al momento de vender. */
public record SaleItem(String productId, String productName, Money unitPrice, int quantity) {

    public SaleItem {
        if (quantity <= 0) {
            throw new ValidationException("La cantidad de «" + productName + "» debe ser mayor que cero.");
        }
    }

    public static SaleItem of(Product product, int quantity) {
        return new SaleItem(product.id(), product.name(), product.price(), quantity);
    }

    public Money lineTotal() {
        return unitPrice.times(quantity);
    }
}
