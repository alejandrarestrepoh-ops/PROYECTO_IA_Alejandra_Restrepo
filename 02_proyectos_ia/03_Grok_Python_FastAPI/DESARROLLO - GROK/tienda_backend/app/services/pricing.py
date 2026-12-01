from datetime import datetime
from sqlalchemy.orm import Session
from sqlalchemy import select, and_
from ..models import Customer, Promotion, MembershipType, Product

class PricingService:
    @staticmethod
    def calculate_line_price(
        db: Session,
        product: Product,
        quantity: int,
        customer: Customer,
        now: datetime = None
    ) -> tuple[float, float]:
        """
        Calcula precio unitario final y descuento total aplicado a la línea.
        Combina: descuento por membresía + descuento por cantidad + promociones activas combinables.
        """
        if now is None:
            now = datetime.utcnow()

        base_price = product.price
        total_discount_percent = 0.0

        # 1. Descuento por membresía Premium
        if customer.membership == MembershipType.PREMIUM:
            total_discount_percent += 10.0  # 10% fijo premium

        # 2. Descuento por volumen
        if quantity >= 10:
            total_discount_percent += 15.0
        elif quantity >= 5:
            total_discount_percent += 8.0

        # 3. Promociones activas combinables
        promos = db.execute(
            select(Promotion).where(
                and_(
                    Promotion.start_date <= now,
                    Promotion.end_date >= now,
                    Promotion.is_combinable == True,
                    Promotion.min_quantity <= quantity
                )
            )
        ).scalars().all()

        for promo in promos:
            total_discount_percent += promo.discount_percent

        # Límite de seguridad: nunca más de 50% de descuento total
        total_discount_percent = min(total_discount_percent, 50.0)

        unit_price_after_discount = base_price * (1 - total_discount_percent / 100)
        line_discount = (base_price - unit_price_after_discount) * quantity

        return round(unit_price_after_discount, 2), round(line_discount, 2)