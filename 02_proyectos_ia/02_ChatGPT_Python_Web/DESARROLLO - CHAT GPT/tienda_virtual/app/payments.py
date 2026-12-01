from __future__ import annotations

import secrets

SUPPORTED_METHODS = {"tarjeta", "paypal", "transferencia"}
METHOD_LABELS = {
    "tarjeta": "Tarjeta",
    "paypal": "PayPal",
    "transferencia": "Transferencia bancaria",
}


def process_payment(method: str, amount_cents: int) -> dict:
    """Simula un pago. No se conecta a bancos ni procesa dinero real."""
    if method not in SUPPORTED_METHODS:
        raise ValueError("Método de pago no soportado.")
    if amount_cents <= 0:
        raise ValueError("El importe del pago debe ser mayor que cero.")

    return {
        "method": method,
        "method_label": METHOD_LABELS[method],
        "status": "aprobado",
        "transaction_ref": f"SIM-{method.upper()}-{secrets.token_hex(4).upper()}",
        "message": f"Pago de demostración aprobado mediante {METHOD_LABELS[method]}. No se realizó ningún cobro real.",
    }
