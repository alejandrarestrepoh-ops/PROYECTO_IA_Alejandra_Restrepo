package com.ventas.domain.model;

/** Medios de pago soportados; cada uno se resuelve con una PaymentStrategy distinta. */
public enum PaymentMethod {
    CARD("Tarjeta"),
    PAYPAL("PayPal"),
    BANK_TRANSFER("Transferencia bancaria");

    private final String label;

    PaymentMethod(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
