package com.ventas.infrastructure.payment;

import com.ventas.application.payment.PaymentDetails;
import com.ventas.domain.exception.PaymentRejectedException;
import com.ventas.domain.model.Money;
import com.ventas.domain.model.PaymentMethod;
import java.time.Clock;
import java.util.Locale;
import java.util.regex.Pattern;

/** Estrategia de pago por transferencia: valida banco de origen y referencia del comprobante. */
public final class BankTransferPaymentStrategy extends SimulatedGatewayStrategy<PaymentDetails.BankTransfer> {

    private static final Pattern REFERENCE = Pattern.compile("[A-Za-z0-9]{6,20}");

    public BankTransferPaymentStrategy(Clock clock) {
        super(PaymentMethod.BANK_TRANSFER, PaymentDetails.BankTransfer.class, clock);
    }

    @Override
    protected void validate(PaymentDetails.BankTransfer transfer) {
        if (transfer.bankName().isBlank()) {
            throw new PaymentRejectedException("Indica el banco desde el que hiciste la transferencia.");
        }
        if (!REFERENCE.matcher(transfer.reference()).matches()) {
            throw new PaymentRejectedException("La referencia de la transferencia debe tener entre 6 y 20 letras o números.");
        }
    }

    @Override
    protected String authorize(PaymentDetails.BankTransfer transfer, Money amount) {
        return "TRF-" + transfer.reference().toUpperCase(Locale.ROOT);
    }
}
