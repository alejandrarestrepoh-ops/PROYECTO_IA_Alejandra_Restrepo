from __future__ import annotations

import os
from datetime import date
from decimal import Decimal, ROUND_HALF_UP

# Fechas promocionales de ejemplo. El negocio puede reemplazarlas mediante
# HOLIDAY_DATES="2026-11-12,2026-12-25" sin cambiar el código.
DEFAULT_HOLIDAY_DATES = {"01-01", "05-01", "07-20", "08-07", "10-31", "12-08", "12-25"}


def _percentage_amount(amount_cents: int, percentage: int) -> int:
    value = (Decimal(amount_cents) * Decimal(percentage) / Decimal(100)).quantize(
        Decimal("1"), rounding=ROUND_HALF_UP
    )
    return int(value)


def configured_holiday_dates() -> set[str]:
    configured = os.getenv("HOLIDAY_DATES", "").strip()
    if not configured:
        return set(DEFAULT_HOLIDAY_DATES)
    return {item.strip() for item in configured.split(",") if item.strip()}


def calculate_discounts(
    subtotal_cents: int,
    item_count: int,
    is_premium: bool,
    today: date | None = None,
    holiday_dates: set[str] | None = None,
) -> dict:
    """Calcula descuentos acumulables, aplicándolos de forma secuencial.

    La regla de volumen considera unidades totales. Cada porcentaje se calcula
    sobre el saldo después del descuento anterior para evitar sobre-descontar.
    """
    if subtotal_cents < 0 or item_count < 0:
        raise ValueError("El subtotal y la cantidad de artículos no pueden ser negativos.")

    current_date = today or date.today()
    holiday_set = holiday_dates if holiday_dates is not None else configured_holiday_dates()
    date_keys = {current_date.isoformat(), current_date.strftime("%m-%d")}
    is_holiday = bool(date_keys.intersection(holiday_set))

    rules: list[tuple[str, str, int, bool]] = []
    if item_count >= 10:
        rules.append(("VOLUMEN", "Compra de 10 o más artículos", 10, True))
    elif item_count >= 5:
        rules.append(("VOLUMEN", "Compra de 5 a 9 artículos", 5, True))
    if is_premium:
        rules.append(("PREMIUM", "Beneficio de cliente premium", 5, True))
    if is_holiday:
        rules.append(("FESTIVO", "Promoción de día festivo", 10, True))

    remaining = subtotal_cents
    details = []
    for code, label, percentage, _ in rules:
        amount = min(remaining, _percentage_amount(remaining, percentage))
        if amount <= 0:
            continue
        details.append(
            {
                "code": code,
                "label": label,
                "percentage": percentage,
                "amount_cents": amount,
            }
        )
        remaining -= amount

    return {
        "discounts": details,
        "discount_total_cents": subtotal_cents - remaining,
        "total_cents": remaining,
        "is_holiday": is_holiday,
    }
