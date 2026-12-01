package com.ventas.domain.model;

/** Descuento efectivamente otorgado por una regla (tabla DESCUENTO_APLICADO). */
public record AppliedDiscount(String ruleName, String description, Money amount) {
}
