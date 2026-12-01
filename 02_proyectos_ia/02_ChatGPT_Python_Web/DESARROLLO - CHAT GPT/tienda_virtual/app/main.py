from __future__ import annotations

import os
from contextlib import asynccontextmanager
from pathlib import Path

from fastapi import FastAPI, Query
from fastapi.responses import FileResponse, JSONResponse
from fastapi.staticfiles import StaticFiles
from dotenv import load_dotenv

from app.database import init_db
from app.schemas import OrderCreate, ProductCreate, ProductUpdate
from app.services import DomainError, StoreService

BASE_DIR = Path(__file__).resolve().parent
load_dotenv(BASE_DIR.parent / ".env")
DEFAULT_DB_PATH = Path(__file__).resolve().parents[1] / "data" / "store.db"
DB_PATH = os.getenv("STORE_DB_PATH", str(DEFAULT_DB_PATH))


@asynccontextmanager
async def lifespan(application: FastAPI):
    init_db(application.state.db_path)
    yield


def create_app(db_path: str | Path = DB_PATH) -> FastAPI:
    application = FastAPI(
        title="Tienda Clara API",
        version="1.0.0",
        description="Prototipo de ventas, pagos simulados, descuentos e inventario.",
        lifespan=lifespan,
    )
    application.state.db_path = str(db_path)
    application.state.store = StoreService(db_path)
    application.mount("/static", StaticFiles(directory=BASE_DIR / "static"), name="static")

    @application.exception_handler(DomainError)
    async def domain_error_handler(request, exc: DomainError):
        return JSONResponse(status_code=exc.status_code, content={"detail": exc.message})

    @application.get("/", include_in_schema=False)
    def home():
        return FileResponse(BASE_DIR / "static" / "index.html")

    @application.get("/api/health")
    def health():
        return {"status": "ok", "application": "Tienda Clara"}

    @application.get("/api/products")
    def get_products():
        return application.state.store.list_products()

    @application.post("/api/products", status_code=201)
    def add_product(payload: ProductCreate):
        return application.state.store.create_product(payload.model_dump())

    @application.patch("/api/products/{product_id}")
    def edit_product(product_id: int, payload: ProductUpdate):
        return application.state.store.update_product(product_id, payload.model_dump(exclude_unset=True))

    @application.get("/api/customers")
    def get_customers():
        return application.state.store.list_customers()

    @application.post("/api/orders", status_code=201)
    def add_order(payload: OrderCreate):
        return application.state.store.create_order(
            customer_id=payload.customer_id,
            items=[item.model_dump() for item in payload.items],
            payment_method=payload.payment_method,
        )

    @application.get("/api/orders")
    def get_orders(limit: int = Query(default=30, ge=1, le=100)):
        return application.state.store.list_orders(limit)

    return application


app = create_app()
