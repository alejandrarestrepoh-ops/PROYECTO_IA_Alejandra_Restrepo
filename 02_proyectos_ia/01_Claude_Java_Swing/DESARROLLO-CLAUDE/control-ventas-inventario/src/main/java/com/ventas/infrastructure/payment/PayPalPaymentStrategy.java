package com.ventas.infrastructure.payment;

import com.ventas.application.payment.PaymentDetails;
import com.ventas.domain.exception.PaymentRejectedException;
import com.ventas.domain.model.Money;
import com.ventas.domain.model.PaymentMethod;
import java.time.Clock;
import java.util.Locale;
import java.util.regex.Pattern;

/** Estrategia de pago con PayPal: valida la cuenta (correo) y simula la autorización. */
public final class PayPalPaymentStrategy extends SimulatedGatewayStrategy<PaymentDetails.PayPal> {

    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    /** Las cuentas de este dominio de prueba son rechazadas por «saldo insuficiente». */
    private static final String NO_FUNDS_DOMAIN = "@sinfondos.test";

    public PayPalPaymentStrategy(Clock clock) {
        super(PaymentMethod.PAYPAL, PaymentDetails.PayPal.class, clock);
    }

    @Override
    protected void validate(PaymentDetails.PayPal paypal) {
        if (!EMAIL.matcher(paypal.accountEmail().trim()).matches()) {
            throw new PaymentRejectedException(
                    "La cuenta de PayPal no es válida. Escribe el correo con el que pagas, por ejemplo nombre@correo.com.");
        }
    }

    @Override
    protected String authorize(PaymentDetails.PayPal paypal, Money amount) {
        if (paypal.accountEmail().trim().toLowerCase(Locale.ROOT).endsWith(NO_FUNDS_DOMAIN)) {
            throw new PaymentRejectedException("PayPal rechazó el pago: la cuenta no tiene saldo suficiente.");
        }
        return newReference("PAYPAL");
    }
}
