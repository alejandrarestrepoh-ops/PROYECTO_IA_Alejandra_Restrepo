from fastapi import FastAPI
from fastapi.staticfiles import StaticFiles
from fastapi.responses import FileResponse
from fastapi.middleware.cors import CORSMiddleware
from sqlalchemy.orm import Session

from .database import engine, Base, SessionLocal
from . import models
from .models import MembershipType
from .routers import orders, products, customers


def seed_demo_data():
    """Inserta datos de demostración solo si la base de datos está vacía."""
    db: Session = SessionLocal()
    try:
        if db.query(models.Product).count() > 0:
            print("ℹ️  Base de datos ya tiene datos. No se cargan datos de demostración.")
            return

        products = [
            models.Product(name="Camiseta Básica Blanca", price=19.90, stock=45),
            models.Product(name="Zapatillas Running Pro", price=89.50, stock=12),
            models.Product(name="Auriculares Bluetooth", price=59.00, stock=8),
            models.Product(name="Mochila Urbana 20L", price=34.90, stock=3),
            models.Product(name="Botella Térmica 750ml", price=24.50, stock=0),
        ]
        db.add_all(products)

        customers = [
            models.Customer(
                name="María López",
                email="maria.lopez@email.com",
                membership=MembershipType.PREMIUM
            ),
            models.Customer(
                name="Carlos Ruiz",
                email="carlos.ruiz@email.com",
                membership=MembershipType.STANDARD
            ),
            models.Customer(
                name="Ana Martínez",
                email="ana.martinez@email.com",
                membership=MembershipType.PREMIUM
            ),
        ]
        db.add_all(customers)

        db.commit()
        print("✅ Datos de demostración cargados correctamente")
    except Exception as e:
        db.rollback()
        print(f"⚠️ Error al cargar datos de demostración: {e}")
    finally:
        db.close()


# Crear tablas
Base.metadata.create_all(bind=engine)

# Cargar datos de demostración
seed_demo_data()

app = FastAPI(
    title="Tienda Backend - Prototipo",
    description="Sistema de ventas con control de inventario seguro y descuentos dinámicos",
    version="1.0.0"
)

# CORS (por si acaso)
app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)

# Archivos estáticos
app.mount("/static", StaticFiles(directory="static"), name="static")

# Interfaz gráfica
@app.get("/")
async def serve_frontend():
    return FileResponse("static/index.html")

# Routers
app.include_router(orders.router)
app.include_router(products.router)
app.include_router(customers.router)