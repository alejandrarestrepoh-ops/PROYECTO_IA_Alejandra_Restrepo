package com.ventas.application.dto;

import com.ventas.domain.model.Money;
import com.ventas.domain.model.Product;
import com.ventas.domain.model.StockLevel;

/** Vista de solo lectura de un producto para la interfaz (la UI nunca ve la entidad mutable). */
public record ProductView(String id, String name, Money price, int stock, StockLevel level) {

    public static ProductView from(Product product) {
        return new ProductView(product.id(), product.name(), product.price(), product.stock(), product.stockLevel());
    }
}
