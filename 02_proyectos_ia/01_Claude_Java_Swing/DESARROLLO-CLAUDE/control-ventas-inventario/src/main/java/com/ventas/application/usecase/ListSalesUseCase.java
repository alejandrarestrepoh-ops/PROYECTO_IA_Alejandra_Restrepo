package com.ventas.application.usecase;

import com.ventas.application.dto.SaleView;
import com.ventas.application.port.SaleRepository;
import java.util.List;

/** CU-06 · Consultar historial de ventas (la más reciente primero). Solo lectura. */
public final class ListSalesUseCase {

    private final SaleRepository sales;

    public ListSalesUseCase(SaleRepository sales) {
        this.sales = sales;
    }

    public List<SaleView> execute() {
        return sales.findAllNewestFirst().stream().map(SaleView::from).toList();
    }
}
