package com.ventas.application.port;

import com.ventas.domain.model.Sale;
import java.util.List;

/** Puerto de salida: persistencia de ventas confirmadas. */
public interface SaleRepository {

    /** Genera el siguiente número de venta. Debe invocarse dentro de una transacción. */
    String nextId();

    /** Registra la venta. Debe invocarse dentro de una transacción. */
    void save(Sale sale);

    List<Sale> findAllNewestFirst();
}
