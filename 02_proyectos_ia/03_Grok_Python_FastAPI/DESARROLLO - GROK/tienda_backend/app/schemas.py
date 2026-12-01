from datetime import datetime
from typing import List, Optional
from pydantic import BaseModel, EmailStr, Field
from enum import Enum

class MembershipType(str, Enum):
    STANDARD = "standard"
    PREMIUM = "premium"

class PaymentMethod(str, Enum):
    CARD = "card"
    PAYPAL = "paypal"
    BANK_TRANSFER = "bank_transfer"

class OrderItemCreate(BaseModel):
    product_id: int
    quantity: int = Field(gt=0)

class OrderCreate(BaseModel):
    customer_id: int
    items: List[OrderItemCreate]
    payment_method: PaymentMethod
    external_reference: Optional[str] = None  # Para transferencias o PayPal

class OrderItemOut(BaseModel):
    product_id: int
    quantity: int
    unit_price: float
    discount_applied: float

    class Config:
        from_attributes = True

class OrderOut(BaseModel):
    id: int
    customer_id: int
    total: float
    status: str
    created_at: datetime
    items: List[OrderItemOut]

    class Config:
        from_attributes = True