from sqlalchemy.orm import Session
from fastapi import HTTPException
from ..models import Payment, PaymentMethod, PaymentStatus, Order

class PaymentService:
    @staticmethod
    def process_payment(
        db: Session,
        order: Order,
        method: PaymentMethod,
        amount: float,
        external_reference: str | None = None
    ) -> Payment:
        """
        Procesa el pago según el método.
        En un sistema real aquí se llamaría a Stripe, PayPal SDK, etc.
        """
        payment = Payment(
            order_id=order.id,
            method=method,
            amount=amount,
            status=PaymentStatus.PENDING,
            external_reference=external_reference
        )
        db.add(payment)
        db.flush()

        try:
            if method == PaymentMethod.CARD:
                # Simulación de cargo a tarjeta
                if amount <= 0:
                    raise ValueError("Monto inválido")
                payment.status = PaymentStatus.COMPLETED
                payment.external_reference = f"CARD-{payment.id}-OK"

            elif method == PaymentMethod.PAYPAL:
                if not external_reference:
                    raise HTTPException(status_code=400, detail="PayPal requiere referencia de transacción")
                payment.status = PaymentStatus.COMPLETED

            elif method == PaymentMethod.BANK_TRANSFER:
                # Solo se registra, queda pendiente de conciliación manual
                payment.status = PaymentStatus.PENDING
                if not external_reference:
                    payment.external_reference = f"TRANSFER-{payment.id}"

            db.flush()
            return payment

        except Exception as e:
            payment.status = PaymentStatus.FAILED
            db.flush()
            raise HTTPException(status_code=402, detail=f"Pago fallido: {str(e)}")