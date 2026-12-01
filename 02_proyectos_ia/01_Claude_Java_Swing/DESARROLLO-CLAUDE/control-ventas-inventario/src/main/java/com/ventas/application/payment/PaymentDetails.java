package com.ventas.application.payment;

import com.ventas.domain.model.PaymentMethod;
import java.time.YearMonth;
import java.util.Objects;

/**
 * Datos de pago específicos de cada medio (tipos cerrados: {@code sealed}).
 * Son datos sensibles: se usan solo para autorizar el cobro, nunca se persisten ni se registran en logs.
 */
public sealed interface PaymentDetails {

    PaymentMethod method();

    record Card(String number, String holder, YearMonth expiry, String cvv) implements PaymentDetails {

        public Card {
            Objects.requireNonNull(number, "number");
            Objects.requireNonNull(holder, "holder");
            Objects.requireNonNull(expiry, "expiry");
            Objects.requireNonNull(cvv, "cvv");
            number = number.replaceAll("[\\s-]", "");
        }

        @Override
        public PaymentMethod method() {
            return PaymentMethod.CARD;
        }

        /** Enmascara el número: el PAN completo y el CVV jamás deben aparecer en logs. */
        @Override
        public String toString() {
            return "Card[****" + number.substring(Math.max(0, number.length() - 4)) + "]";
        }
    }

    record PayPal(String accountEmail) implements PaymentDetails {

        public PayPal {
            Objects.requireNonNull(accountEmail, "accountEmail");
        }

        @Override
        public PaymentMethod method() {
            return PaymentMethod.PAYPAL;
        }
    }

    record BankTransfer(String bankName, String reference) implements PaymentDetails {

        public BankTransfer {
            Objects.requireNonNull(bankName, "bankName");
            Objects.requireNonNull(reference, "reference");
        }

        @Override
        public PaymentMethod method() {
            return PaymentMethod.BANK_TRANSFER;
        }
    }
}
