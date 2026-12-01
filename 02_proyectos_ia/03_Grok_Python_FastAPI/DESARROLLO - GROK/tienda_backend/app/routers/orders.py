from fastapi import APIRouter, Depends, HTTPException
from sqlalchemy.orm import Session
from ..database import get_db
from .. import models, schemas
from ..services.inventory import InventoryService
from ..services.pricing import PricingService
from ..services.payment import PaymentService

router = APIRouter(prefix="/orders", tags=["orders"])

@router.post("/", response_model=schemas.OrderOut)
def create_order(order_in: schemas.OrderCreate, db: Session = Depends(get_db)):
    # 1. Validar cliente
    customer = db.get(models.Customer, order_in.customer_id)
    if not customer:
        raise HTTPException(status_code=404, detail="Cliente no encontrado")

    # 2. Reservar stock de TODOS los productos (transacción atómica)
    reserved_products = []
    try:
        for item in order_in.items:
            product = InventoryService.reserve_stock(db, item.product_id, item.quantity)
            reserved_products.append((product, item.quantity))
    except HTTPException:
        db.rollback()
        raise

    # 3. Calcular precios con descuentos
    order_items = []
    total = 0.0

    for product, qty in reserved_products:
        unit_price, line_discount = PricingService.calculate_line_price(
            db, product, qty, customer
        )
        order_item = models.OrderItem(
            product_id=product.id,
            quantity=qty,
            unit_price=unit_price,
            discount_applied=line_discount
        )
        order_items.append(order_item)
        total += unit_price * qty

    # 4. Crear la orden
    order = models.Order(
        customer_id=customer.id,
        total=round(total, 2),
        status="confirmed"
    )
    db.add(order)
    db.flush()

    for oi in order_items:
        oi.order_id = order.id
        db.add(oi)

    # 5. Procesar pago
    try:
        PaymentService.process_payment(
            db,
            order,
            order_in.payment_method,
            order.total,
            order_in.external_reference
        )
    except HTTPException:
        # Si el pago falla, devolvemos el stock
        for product, qty in reserved_products:
            InventoryService.release_stock(db, product.id, qty)
        db.rollback()
        raise

    db.commit()
    db.refresh(order)
    return order