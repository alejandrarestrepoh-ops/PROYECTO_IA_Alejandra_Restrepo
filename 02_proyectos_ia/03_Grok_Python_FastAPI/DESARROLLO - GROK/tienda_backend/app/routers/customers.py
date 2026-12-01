from fastapi import APIRouter, Depends
from sqlalchemy.orm import Session
from typing import List
from pydantic import BaseModel
from ..database import get_db
from .. import models

router = APIRouter(prefix="/customers", tags=["customers"])

class CustomerOut(BaseModel):
    id: int
    name: str
    email: str
    membership: str

    class Config:
        from_attributes = True

@router.get("/", response_model=List[CustomerOut])
def list_customers(db: Session = Depends(get_db)):
    return db.query(models.Customer).all()