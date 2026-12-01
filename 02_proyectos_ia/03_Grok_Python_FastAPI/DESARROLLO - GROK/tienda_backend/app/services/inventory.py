from sqlalchemy.orm import Session
from sqlalchemy import select
from fastapi import HTTPException
from ..models import Product

class InventoryService:
    @staticmethod
    def reserve_stock(db: Session, product_id: int, quantity: int) -> Product:
        """
        Reserva stock de forma segura usando optimistic locking.
        Si el stock no alcanza o alguien más lo tomó, lanza error.
        """
        product = db.execute(
            select(Product).where(Product.id == product_id).with_for_update()
        ).scalar_one_or_none()

        if not product:
            raise HTTPException(status_code=404, detail=f"Producto {product_id} no existe")

        if product.stock < quantity:
            raise HTTPException(
                status_code=409,
                detail=f"Stock insuficiente para producto {product_id}. Disponible: {product.stock}"
            )

        product.stock -= quantity
        product.version += 1
        db.flush()
        return product

    @staticmethod
    def release_stock(db: Session, product_id: int, quantity: int):
        """Devuelve stock (por si falla el pago)."""
        product = db.get(Product, product_id)
        if product:
            product.stock += quantity
            product.version += 1
            db.flush()