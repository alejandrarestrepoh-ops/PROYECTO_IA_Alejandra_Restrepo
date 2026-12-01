import pytest
from sqlalchemy import create_engine
from sqlalchemy.orm import sessionmaker
from fastapi.testclient import TestClient
from app.main import app
from app.database import Base, get_db
from app.models import Product, Customer, MembershipType

# Base de datos en memoria para tests
engine = create_engine("sqlite:///:memory:")
TestingSessionLocal = sessionmaker(bind=engine)

def override_get_db():
    db = TestingSessionLocal()
    try:
        yield db
    finally:
        db.close()

app.dependency_overrides[get_db] = override_get_db

@pytest.fixture(autouse=True)
def setup_db():
    Base.metadata.create_all(bind=engine)
    db = TestingSessionLocal()
    db.add(Product(id=1, name="Zapatillas", price=100.0, stock=10))
    db.add(Customer(id=1, name="Ana Premium", email="ana@test.com", membership=MembershipType.PREMIUM))
    db.commit()
    db.close()
    yield
    Base.metadata.drop_all(bind=engine)

client = TestClient(app)

def test_create_order_success_with_discount():
    response = client.post("/orders/", json={
        "customer_id": 1,
        "items": [{"product_id": 1, "quantity": 6}],
        "payment_method": "card"
    })
    assert response.status_code == 200
    data = response.json()
    assert data["total"] < 600  # Debe haber aplicado descuentos (premium + volumen)
    assert data["status"] == "confirmed"

def test_create_order_stock_fails():
    # Intentamos comprar más de lo disponible
    response = client.post("/orders/", json={
        "customer_id": 1,
        "items": [{"product_id": 1, "quantity": 20}],
        "payment_method": "paypal",
        "external_reference": "PAYPAL-123"
    })
    assert response.status_code == 409
    assert "Stock insuficiente" in response.json()["detail"]