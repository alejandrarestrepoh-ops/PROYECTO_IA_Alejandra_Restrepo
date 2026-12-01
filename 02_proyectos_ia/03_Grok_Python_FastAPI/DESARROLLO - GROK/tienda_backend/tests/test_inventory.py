import pytest
from sqlalchemy import create_engine
from sqlalchemy.orm import sessionmaker
from fastapi import HTTPException
from app.database import Base
from app.models import Product
from app.services.inventory import InventoryService

@pytest.fixture
def db_session():
    engine = create_engine("sqlite:///:memory:")
    Base.metadata.create_all(engine)
    Session = sessionmaker(bind=engine)
    session = Session()
    # Datos de prueba
    p = Product(id=1, name="Camiseta", price=20.0, stock=5)
    session.add(p)
    session.commit()
    yield session
    session.close()

def test_reserve_stock_ok(db_session):
    product = InventoryService.reserve_stock(db_session, 1, 3)
    assert product.stock == 2
    assert product.version == 1

def test_reserve_stock_insufficient(db_session):
    with pytest.raises(HTTPException) as exc:
        InventoryService.reserve_stock(db_session, 1, 10)
    assert exc.value.status_code == 409
    assert "Stock insuficiente" in exc.value.detail