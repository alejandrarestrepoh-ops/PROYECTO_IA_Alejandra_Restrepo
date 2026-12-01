package com.ventas.infrastructure.payment;

import com.ventas.application.payment.PaymentDetails;
import com.ventas.application.payment.PaymentStrategy;
import com.ventas.domain.exception.PaymentRejectedException;
import com.ventas.domain.model.Money;
import com.ventas.domain.model.Payment;
import com.ventas.domain.model.PaymentMethod;
import java.time.Clock;
import java.util.Locale;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Plantilla común (Template Method) de las estrategias de pago simuladas:
 * comprueba el tipo de datos, valida, autoriza y construye el {@link Payment}.
 * Cada estrategia concreta solo aporta sus reglas de {@code validate} y {@code authorize}.
 */
abstract class SimulatedGatewayStrategy<D extends PaymentDetails> implements PaymentStrategy {

    private static final Logger LOG = Logger.getLogger(SimulatedGatewayStrategy.class.getName());

    private final PaymentMethod method;
    private final Class<D> detailsType;
    private final Clock clock;

    protected SimulatedGatewayStrategy(PaymentMethod method, Class<D> detailsType, Clock clock) {
        this.method = method;
        this.detailsType = detailsType;
        this.clock = clock;
    }

    @Override
    public final PaymentMethod method() {
        return method;
    }

    @Override
    public final Payment pay(Money amount, PaymentDetails details) {
        if (!detailsType.isInstance(details)) {
            throw new PaymentRejectedException("Los datos de pago no corresponden al método " + method.label() + ".");
        }
        D typed = detailsType.cast(details);
        validate(typed);
        String reference = authorize(typed, amount);
        LOG.log(Level.INFO, "Pago APROBADO: método={0}, monto={1}, ref={2}", new Object[] {method, amount, reference});
        return new Payment(method, reference, amount, clock.instant());
    }

    protected final Clock clock() {
        return clock;
    }

    /** Valida formato y vigencia de los datos; lanza {@link PaymentRejectedException} si no son válidos. */
    protected abstract void validate(D details);

    /** Simula la respuesta del emisor o la pasarela y devuelve la referencia de la operación. */
    protected abstract String authorize(D details, Money amount);

    protected static String newReference(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
    }
}
