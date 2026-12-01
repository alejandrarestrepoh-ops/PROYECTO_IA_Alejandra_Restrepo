package com.ventas.application.usecase;

import com.ventas.application.dto.ProductView;
import com.ventas.application.port.ProductRepository;
import java.util.List;

/** CU-04 · Consultar inventario y catálogo. Solo lectura. */
public final class ListProductsUseCase {

    private final ProductRepository products;

    public ListProductsUseCase(ProductRepository products) {
        this.products = products;
    }

    public List<ProductView> execute() {
        return products.findAll().stream().map(ProductView::from).toList();
    }
}
