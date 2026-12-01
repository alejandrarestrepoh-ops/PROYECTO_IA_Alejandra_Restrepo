package com.ventas.application.port;

import java.util.function.Supplier;

/**
 * Puerto de salida: unidad de trabajo atómica y aislada.
 * Contrato: si {@code work} lanza una excepción, TODOS los cambios hechos dentro se revierten (rollback);
 * mientras se ejecuta, ninguna otra transacción puede observar ni modificar los datos en conflicto.
 */
public interface TransactionManager {

    <T> T execute(Supplier<T> work);
}
