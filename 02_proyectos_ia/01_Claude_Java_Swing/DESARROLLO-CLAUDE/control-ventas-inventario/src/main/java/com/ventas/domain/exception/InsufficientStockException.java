package com.ventas.domain.exception;

/** Se intentó descontar más unidades de las disponibles; evita saldos negativos. */
public class InsufficientStockException extends DomainException {

    private static final long serialVersionUID = 1L;

    private final String productName;
    private final int available;
    private final int requested;

    public InsufficientStockException(String productName, int available, int requested) {
        super(String.format("Stock insuficiente para «%s»: hay %d disponibles y se pidieron %d.",
                productName, available, requested));
        this.productName = productName;
        this.available = available;
        this.requested = requested;
    }

    public String productName() {
        return productName;
    }

    public int available() {
        return available;
    }

    public int requested() {
        return requested;
    }
}
