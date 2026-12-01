package com.ventas.infrastructure.payment;

import com.ventas.application.payment.PaymentDetails;
import com.ventas.domain.exception.PaymentRejectedException;
import com.ventas.domain.model.Money;
import com.ventas.domain.model.PaymentMethod;
import java.time.Clock;
import java.time.YearMonth;

/** Estrategia de pago con tarjeta: valida número (Luhn), titular, vencimiento y CVV. */
public final class CardPaymentStrategy extends SimulatedGatewayStrategy<PaymentDetails.Card> {

    /** Número de prueba que el banco simulado siempre rechaza por fondos insuficientes. */
    private static final String DECLINED_TEST_CARD = "4000000000000002";

    public CardPaymentStrategy(Clock clock) {
        super(PaymentMethod.CARD, PaymentDetails.Card.class, clock);
    }

    @Override
    protected void validate(PaymentDetails.Card card) {
        requireValidNumber(card.number());
        requireHolder(card.holder());
        requireNotExpired(card.expiry());
        requireSecurityCode(card.cvv());
    }

    @Override
    protected String authorize(PaymentDetails.Card card, Money amount) {
        if (DECLINED_TEST_CARD.equals(card.number())) {
            throw new PaymentRejectedException("El banco emisor rechazó la tarjeta por fondos insuficientes.");
        }
        return newReference("CARD");
    }

    private static void requireValidNumber(String number) {
        if (!number.matches("\\d{13,19}") || !passesLuhn(number)) {
            throw new PaymentRejectedException("El número de tarjeta no es válido. Revisa que tenga entre 13 y 19 dígitos.");
        }
    }

    private static void requireHolder(String holder) {
        if (holder.isBlank()) {
            throw new PaymentRejectedException("Escribe el nombre del titular tal como aparece en la tarjeta.");
        }
    }

    private void requireNotExpired(YearMonth expiry) {
        if (expiry.isBefore(YearMonth.now(clock()))) {
            throw new PaymentRejectedException("La tarjeta está vencida. Usa otra tarjeta o elige otro método de pago.");
        }
    }

    private static void requireSecurityCode(String cvv) {
        if (!cvv.matches("\\d{3,4}")) {
            throw new PaymentRejectedException("El código de seguridad (CVV) debe tener 3 o 4 dígitos.");
        }
    }

    /** Algoritmo de Luhn: detecta errores de digitación en el número de tarjeta. */
    private static boolean passesLuhn(String digits) {
        int sum = 0;
        boolean doubleDigit = false;
        for (int i = digits.length() - 1; i >= 0; i--) {
            int value = (digits.charAt(i) - '0') * (doubleDigit ? 2 : 1);
            sum += value / 10 + value % 10;
            doubleDigit = !doubleDigit;
        }
        return sum % 10 == 0;
    }
}
