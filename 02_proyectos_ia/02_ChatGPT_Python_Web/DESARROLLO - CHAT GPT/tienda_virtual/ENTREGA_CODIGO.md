# Tienda Clara — entrega completa de código

Este documento reproduce íntegramente los archivos del proyecto, en el orden de creación. El paquete ZIP contiene la misma estructura lista para ejecutar.

## Estructura del proyecto

```text
tienda_virtual/
├── requirements.txt
├── .env.example
├── .gitignore
├── ENTREGA_CODIGO.md
├── README.md
├── app/
│   ├── __init__.py
│   ├── database.py
│   ├── discounts.py
│   ├── payments.py
│   ├── services.py
│   ├── schemas.py
│   ├── main.py
│   └── static/
│       ├── index.html
│       ├── styles.css
│       └── app.js
└── tests/
    ├── __init__.py
    ├── test_discounts.py
    └── test_inventory_orders.py
```

## Paso 1: requirements.txt

Crea el archivo: `requirements.txt`

Copia este código:

````text
fastapi>=0.115,<1.0
uvicorn[standard]>=0.30,<1.0
pydantic>=2.7,<3.0
python-dotenv>=1.0,<2.0
````

Justificación: Fija las dependencias del servidor web, validación de datos y carga de configuración para una instalación reproducible.

## Paso 2: .env.example

Crea el archivo: `.env.example`

Copia este código:

````text
# Fechas de promoción festiva adicionales o personalizadas, separadas por coma.
# Se aceptan formatos YYYY-MM-DD y MM-DD.
HOLIDAY_DATES=11-27,12-25

# Ruta de la base de datos. En producción, usa una ruta persistente y protegida.
STORE_DB_PATH=data/store.db
````

Justificación: Documenta variables de entorno para personalizar fechas promocionales y ubicación de la base de datos.

## Paso 3: .gitignore

Crea el archivo: `.gitignore`

Copia este código:

````text
.venv/
__pycache__/
*.py[cod]
.pytest_cache/
data/
.env
````

Justificación: Evita versionar entornos virtuales, cachés, secretos y la base de datos local.

## Paso 4: app/__init__.py

Crea el archivo: `app/__init__.py`

Copia este código:

````python
"""Aplicación de gestión de ventas e inventario."""
````

Justificación: Marca app como paquete Python para importar sus módulos de forma estable.

## Paso 5: app/database.py

Crea el archivo: `app/database.py`

Copia este código:

````python
from __future__ import annotations

import sqlite3
from pathlib import Path

SEED_PRODUCTS = [
    ("Auriculares inalámbricos", "AUD-001", "Audio Bluetooth con estuche de carga.", 129900, 18),
    ("Teclado mecánico", "TEC-002", "Teclado compacto con retroiluminación.", 219900, 12),
    ("Mouse ergonómico", "MOU-003", "Mouse inalámbrico de diseño ergonómico.", 89900, 25),
    ("Soporte para portátil", "SOP-004", "Soporte ajustable de aluminio.", 74900, 20),
    ("Cámara web HD", "CAM-005", "Cámara web 1080p con micrófono.", 159900, 9),
    ("Parlante portátil", "PAR-006", "Parlante Bluetooth resistente al agua.", 179900, 14),
]

SEED_CUSTOMERS = [
    ("Cliente frecuente", "frecuente@ejemplo.com", 1),
    ("Cliente nuevo", "nuevo@ejemplo.com", 0),
    ("Cliente corporativo", "empresa@ejemplo.com", 1),
]


def connect(db_path: str | Path) -> sqlite3.Connection:
    """Abre una conexión independiente por operación/request."""
    path = str(db_path)
    if path != ":memory:":
        Path(path).parent.mkdir(parents=True, exist_ok=True)
    connection = sqlite3.connect(path, timeout=15, isolation_level=None)
    connection.row_factory = sqlite3.Row
    connection.execute("PRAGMA foreign_keys = ON")
    connection.execute("PRAGMA busy_timeout = 15000")
    if path != ":memory:":
        connection.execute("PRAGMA journal_mode = WAL")
    return connection


def init_db(db_path: str | Path) -> None:
    """Crea el esquema y agrega datos de demostración una sola vez."""
    connection = connect(db_path)
    try:
        connection.executescript(
            """
            CREATE TABLE IF NOT EXISTS products (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                sku TEXT NOT NULL UNIQUE,
                description TEXT NOT NULL DEFAULT '',
                price_cents INTEGER NOT NULL CHECK (price_cents > 0),
                stock INTEGER NOT NULL DEFAULT 0 CHECK (stock >= 0),
                active INTEGER NOT NULL DEFAULT 1 CHECK (active IN (0, 1)),
                created_at TEXT NOT NULL DEFAULT (datetime('now'))
            );

            CREATE TABLE IF NOT EXISTS customers (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                email TEXT NOT NULL UNIQUE,
                is_premium INTEGER NOT NULL DEFAULT 0 CHECK (is_premium IN (0, 1))
            );

            CREATE TABLE IF NOT EXISTS orders (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                order_number TEXT NOT NULL UNIQUE,
                customer_id INTEGER NOT NULL REFERENCES customers(id),
                subtotal_cents INTEGER NOT NULL,
                discount_cents INTEGER NOT NULL,
                total_cents INTEGER NOT NULL,
                discount_details TEXT NOT NULL,
                payment_method TEXT NOT NULL,
                payment_status TEXT NOT NULL,
                transaction_ref TEXT NOT NULL,
                created_at TEXT NOT NULL DEFAULT (datetime('now'))
            );

            CREATE TABLE IF NOT EXISTS order_items (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                order_id INTEGER NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
                product_id INTEGER NOT NULL REFERENCES products(id),
                product_name TEXT NOT NULL,
                sku TEXT NOT NULL,
                unit_price_cents INTEGER NOT NULL,
                quantity INTEGER NOT NULL CHECK (quantity > 0),
                line_total_cents INTEGER NOT NULL
            );

            CREATE INDEX IF NOT EXISTS idx_orders_created_at ON orders(created_at DESC);
            CREATE INDEX IF NOT EXISTS idx_order_items_order_id ON order_items(order_id);
            """
        )

        if connection.execute("SELECT COUNT(*) FROM products").fetchone()[0] == 0:
            connection.executemany(
                "INSERT INTO products (name, sku, description, price_cents, stock) VALUES (?, ?, ?, ?, ?)",
                SEED_PRODUCTS,
            )

        if connection.execute("SELECT COUNT(*) FROM customers").fetchone()[0] == 0:
            connection.executemany(
                "INSERT INTO customers (name, email, is_premium) VALUES (?, ?, ?)",
                SEED_CUSTOMERS,
            )
    finally:
        connection.close()
````

Justificación: Define el esquema relacional, claves foráneas, restricciones de stock no negativo y datos de demostración.

## Paso 6: app/discounts.py

Crea el archivo: `app/discounts.py`

Copia este código:

````python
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
````

Justificación: Centraliza las reglas de descuentos acumulables y su redondeo monetario, manteniendo el cálculo testeable.

## Paso 7: app/payments.py

Crea el archivo: `app/payments.py`

Copia este código:

````python
from __future__ import annotations

import secrets

SUPPORTED_METHODS = {"tarjeta", "paypal", "transferencia"}
METHOD_LABELS = {
    "tarjeta": "Tarjeta",
    "paypal": "PayPal",
    "transferencia": "Transferencia bancaria",
}


def process_payment(method: str, amount_cents: int) -> dict:
    """Simula un pago. No se conecta a bancos ni procesa dinero real."""
    if method not in SUPPORTED_METHODS:
        raise ValueError("Método de pago no soportado.")
    if amount_cents <= 0:
        raise ValueError("El importe del pago debe ser mayor que cero.")

    return {
        "method": method,
        "method_label": METHOD_LABELS[method],
        "status": "aprobado",
        "transaction_ref": f"SIM-{method.upper()}-{secrets.token_hex(4).upper()}",
        "message": f"Pago de demostración aprobado mediante {METHOD_LABELS[method]}. No se realizó ningún cobro real.",
    }
````

Justificación: Aísla la simulación de Tarjeta, PayPal y Transferencia sin capturar ni enviar datos bancarios reales.

## Paso 8: app/services.py

Crea el archivo: `app/services.py`

Copia este código:

````python
from __future__ import annotations

import json
import secrets
import sqlite3
from collections import defaultdict
from datetime import datetime
from decimal import Decimal, ROUND_HALF_UP
from pathlib import Path

from app.database import connect
from app.discounts import calculate_discounts
from app.payments import process_payment


class DomainError(Exception):
    def __init__(self, message: str, status_code: int = 400):
        super().__init__(message)
        self.message = message
        self.status_code = status_code


def money_to_cents(value: Decimal | int | float | str) -> int:
    amount = Decimal(str(value)).quantize(Decimal("0.01"), rounding=ROUND_HALF_UP)
    return int(amount * 100)


def cents_to_money(value: int) -> float:
    return round(value / 100, 2)


class StoreService:
    def __init__(self, db_path: str | Path):
        self.db_path = str(db_path)

    def list_products(self) -> list[dict]:
        connection = connect(self.db_path)
        try:
            rows = connection.execute(
                "SELECT id, name, sku, description, price_cents, stock, active FROM products WHERE active = 1 ORDER BY id DESC"
            ).fetchall()
            return [self._product_dict(row) for row in rows]
        finally:
            connection.close()

    def create_product(self, data: dict) -> dict:
        name = str(data["name"]).strip()
        sku = str(data["sku"]).strip().upper()
        description = str(data.get("description") or "").strip()
        if not name or not sku:
            raise DomainError("El nombre y el SKU son obligatorios.")
        price_cents = money_to_cents(data["price"])
        if price_cents <= 0:
            raise DomainError("El precio debe ser mayor que cero.")
        stock = int(data["stock"])
        if stock < 0:
            raise DomainError("El stock no puede ser negativo.")

        connection = connect(self.db_path)
        try:
            connection.execute("BEGIN IMMEDIATE")
            cursor = connection.execute(
                "INSERT INTO products (name, sku, description, price_cents, stock) VALUES (?, ?, ?, ?, ?)",
                (name, sku, description, price_cents, stock),
            )
            row = connection.execute("SELECT * FROM products WHERE id = ?", (cursor.lastrowid,)).fetchone()
            connection.commit()
            return self._product_dict(row)
        except sqlite3.IntegrityError as exc:
            connection.rollback()
            raise DomainError("Ya existe un producto con ese SKU.", 409) from exc
        except Exception:
            connection.rollback()
            raise
        finally:
            connection.close()

    def update_product(self, product_id: int, data: dict) -> dict:
        allowed = {key: value for key, value in data.items() if value is not None}
        if not allowed:
            raise DomainError("Debes indicar al menos un campo para actualizar.")
        connection = connect(self.db_path)
        try:
            connection.execute("BEGIN IMMEDIATE")
            current = connection.execute(
                "SELECT * FROM products WHERE id = ? AND active = 1", (product_id,)
            ).fetchone()
            if current is None:
                raise DomainError("Producto no encontrado.", 404)

            fields = {}
            if "name" in allowed:
                fields["name"] = str(allowed["name"]).strip()
            if "sku" in allowed:
                fields["sku"] = str(allowed["sku"]).strip().upper()
            if "description" in allowed:
                fields["description"] = str(allowed["description"] or "").strip()
            if "price" in allowed:
                fields["price_cents"] = money_to_cents(allowed["price"])
            if "stock" in allowed:
                fields["stock"] = int(allowed["stock"])
            if "active" in allowed:
                fields["active"] = 1 if allowed["active"] else 0

            if fields.get("price_cents", 1) <= 0 or fields.get("stock", 0) < 0:
                raise DomainError("El precio debe ser positivo y el stock no puede ser negativo.")
            if "name" in fields and not fields["name"]:
                raise DomainError("El nombre no puede estar vacío.")
            if "sku" in fields and not fields["sku"]:
                raise DomainError("El SKU no puede estar vacío.")

            assignments = ", ".join(f"{column} = ?" for column in fields)
            connection.execute(
                f"UPDATE products SET {assignments} WHERE id = ?",
                (*fields.values(), product_id),
            )
            row = connection.execute("SELECT * FROM products WHERE id = ?", (product_id,)).fetchone()
            connection.commit()
            return self._product_dict(row)
        except sqlite3.IntegrityError as exc:
            connection.rollback()
            raise DomainError("El SKU ya está asignado a otro producto.", 409) from exc
        except Exception:
            connection.rollback()
            raise
        finally:
            connection.close()

    def list_customers(self) -> list[dict]:
        connection = connect(self.db_path)
        try:
            rows = connection.execute(
                "SELECT id, name, email, is_premium FROM customers ORDER BY name"
            ).fetchall()
            return [
                {"id": row["id"], "name": row["name"], "email": row["email"], "is_premium": bool(row["is_premium"])}
                for row in rows
            ]
        finally:
            connection.close()

    def create_order(self, customer_id: int, items: list[dict], payment_method: str) -> dict:
        if payment_method not in {"tarjeta", "paypal", "transferencia"}:
            raise DomainError("Selecciona un método de pago válido.")
        if not items:
            raise DomainError("El carrito está vacío.")

        quantities: dict[int, int] = defaultdict(int)
        for item in items:
            product_id = int(item["product_id"])
            quantity = int(item["quantity"])
            if product_id <= 0 or quantity <= 0 or quantity > 100:
                raise DomainError("Cada artículo debe tener un producto y una cantidad entre 1 y 100.")
            quantities[product_id] += quantity
        if any(quantity > 100 for quantity in quantities.values()):
            raise DomainError("La cantidad máxima por producto es 100 unidades.")

        connection = connect(self.db_path)
        try:
            # BEGIN IMMEDIATE serializa las escrituras: dos ventas simultáneas no
            # pueden leer el mismo stock disponible y venderlo dos veces.
            connection.execute("BEGIN IMMEDIATE")
            customer = connection.execute(
                "SELECT id, name, is_premium FROM customers WHERE id = ?", (customer_id,)
            ).fetchone()
            if customer is None:
                raise DomainError("El cliente seleccionado no existe.", 404)

            products = {}
            subtotal_cents = 0
            total_units = sum(quantities.values())
            order_lines = []
            for product_id, quantity in quantities.items():
                product = connection.execute(
                    "SELECT id, name, sku, price_cents, stock, active FROM products WHERE id = ?",
                    (product_id,),
                ).fetchone()
                if product is None or not product["active"]:
                    raise DomainError(f"El producto #{product_id} no está disponible.", 404)
                if product["stock"] < quantity:
                    raise DomainError(
                        f"Stock insuficiente para {product['name']}. Disponible: {product['stock']}; solicitado: {quantity}.",
                        409,
                    )
                line_total = product["price_cents"] * quantity
                subtotal_cents += line_total
                products[product_id] = product
                order_lines.append(
                    {
                        "product_id": product_id,
                        "product_name": product["name"],
                        "sku": product["sku"],
                        "unit_price_cents": product["price_cents"],
                        "quantity": quantity,
                        "line_total_cents": line_total,
                    }
                )

            pricing = calculate_discounts(
                subtotal_cents=subtotal_cents,
                item_count=total_units,
                is_premium=bool(customer["is_premium"]),
            )
            payment = process_payment(payment_method, pricing["total_cents"])

            # Solo se descuenta stock después de validar todos los ítems y con
            # actualización condicionada para impedir inventario negativo.
            for product_id, quantity in quantities.items():
                cursor = connection.execute(
                    "UPDATE products SET stock = stock - ? WHERE id = ? AND stock >= ? AND active = 1",
                    (quantity, product_id, quantity),
                )
                if cursor.rowcount != 1:
                    raise DomainError("El stock cambió durante la compra. Actualiza el carrito e inténtalo de nuevo.", 409)

            order_number = f"PED-{datetime.now().strftime('%Y%m%d-%H%M%S')}-{secrets.token_hex(2).upper()}"
            cursor = connection.execute(
                """INSERT INTO orders
                (order_number, customer_id, subtotal_cents, discount_cents, total_cents,
                 discount_details, payment_method, payment_status, transaction_ref)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)""",
                (
                    order_number,
                    customer_id,
                    subtotal_cents,
                    pricing["discount_total_cents"],
                    pricing["total_cents"],
                    json.dumps(pricing["discounts"], ensure_ascii=False),
                    payment_method,
                    payment["status"],
                    payment["transaction_ref"],
                ),
            )
            order_id = cursor.lastrowid
            connection.executemany(
                """INSERT INTO order_items
                (order_id, product_id, product_name, sku, unit_price_cents, quantity, line_total_cents)
                VALUES (?, ?, ?, ?, ?, ?, ?)""",
                [
                    (
                        order_id,
                        line["product_id"],
                        line["product_name"],
                        line["sku"],
                        line["unit_price_cents"],
                        line["quantity"],
                        line["line_total_cents"],
                    )
                    for line in order_lines
                ],
            )
            connection.commit()
            return {
                "id": order_id,
                "order_number": order_number,
                "customer": customer["name"],
                "items": order_lines,
                "subtotal": cents_to_money(subtotal_cents),
                "discount_total": cents_to_money(pricing["discount_total_cents"]),
                "discounts": pricing["discounts"],
                "total": cents_to_money(pricing["total_cents"]),
                "payment": payment,
                "payment_status": payment["status"],
                "created_at": datetime.now().isoformat(timespec="seconds"),
            }
        except Exception:
            connection.rollback()
            raise
        finally:
            connection.close()

    def list_orders(self, limit: int = 30) -> list[dict]:
        connection = connect(self.db_path)
        try:
            orders = connection.execute(
                """SELECT o.*, c.name AS customer_name
                FROM orders o JOIN customers c ON c.id = o.customer_id
                ORDER BY o.id DESC LIMIT ?""",
                (max(1, min(limit, 100)),),
            ).fetchall()
            result = []
            for order in orders:
                lines = connection.execute(
                    "SELECT product_name, sku, quantity, unit_price_cents, line_total_cents FROM order_items WHERE order_id = ?",
                    (order["id"],),
                ).fetchall()
                result.append(
                    {
                        "id": order["id"],
                        "order_number": order["order_number"],
                        "customer": order["customer_name"],
                        "subtotal": cents_to_money(order["subtotal_cents"]),
                        "discount_total": cents_to_money(order["discount_cents"]),
                        "total": cents_to_money(order["total_cents"]),
                        "discounts": json.loads(order["discount_details"]),
                        "payment_method": order["payment_method"],
                        "payment_status": order["payment_status"],
                        "transaction_ref": order["transaction_ref"],
                        "created_at": order["created_at"],
                        "items": [
                            {
                                "product_name": line["product_name"],
                                "sku": line["sku"],
                                "quantity": line["quantity"],
                                "unit_price": cents_to_money(line["unit_price_cents"]),
                                "line_total": cents_to_money(line["line_total_cents"]),
                            }
                            for line in lines
                        ],
                    }
                )
            return result
        finally:
            connection.close()

    @staticmethod
    def _product_dict(row: sqlite3.Row) -> dict:
        return {
            "id": row["id"],
            "name": row["name"],
            "sku": row["sku"],
            "description": row["description"],
            "price": cents_to_money(row["price_cents"]),
            "stock": row["stock"],
            "active": bool(row["active"]),
        }
````

Justificación: Implementa catálogo, clientes, pedidos y persistencia; la transacción inmediata junto con la actualización condicionada protege el inventario ante concurrencia.

## Paso 9: app/schemas.py

Crea el archivo: `app/schemas.py`

Copia este código:

````python
from decimal import Decimal
from typing import Literal

from pydantic import BaseModel, Field


class ProductCreate(BaseModel):
    name: str = Field(min_length=2, max_length=100)
    sku: str = Field(min_length=2, max_length=40)
    description: str = Field(default="", max_length=500)
    price: Decimal = Field(gt=0, max_digits=12, decimal_places=2)
    stock: int = Field(ge=0, le=100000)


class ProductUpdate(BaseModel):
    name: str | None = Field(default=None, min_length=2, max_length=100)
    sku: str | None = Field(default=None, min_length=2, max_length=40)
    description: str | None = Field(default=None, max_length=500)
    price: Decimal | None = Field(default=None, gt=0, max_digits=12, decimal_places=2)
    stock: int | None = Field(default=None, ge=0, le=100000)
    active: bool | None = None


class OrderItemInput(BaseModel):
    product_id: int = Field(gt=0)
    quantity: int = Field(ge=1, le=100)


class OrderCreate(BaseModel):
    customer_id: int = Field(gt=0)
    items: list[OrderItemInput] = Field(min_length=1)
    payment_method: Literal["tarjeta", "paypal", "transferencia"]
````

Justificación: Valida las entradas HTTP y limita formatos, cantidades y métodos de pago antes de ejecutar la lógica de negocio.

## Paso 10: app/main.py

Crea el archivo: `app/main.py`

Copia este código:

````python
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
````

Justificación: Expone la API REST, gestiona el ciclo de vida de la aplicación, carga configuración local y sirve los archivos estáticos.

## Paso 11: app/static/index.html

Crea el archivo: `app/static/index.html`

Copia este código:

````html
<!doctype html>
<html lang="es">
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <meta name="theme-color" content="#f5f7fb">
  <title>Tienda Clara · Ventas e inventario</title>
  <link rel="preconnect" href="https://fonts.googleapis.com">
  <link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
  <link href="https://fonts.googleapis.com/css2?family=DM+Sans:wght@400;500;600;700;800&family=Manrope:wght@600;700;800&display=swap" rel="stylesheet">
  <link rel="stylesheet" href="/static/styles.css">
</head>
<body>
  <div class="app-shell">
    <aside class="sidebar">
      <a class="brand" href="#inicio" aria-label="Tienda Clara inicio">
        <span class="brand-mark">tc</span>
        <span><strong>tienda clara</strong><small>panel de gestión</small></span>
      </a>
      <div class="side-label">MENÚ PRINCIPAL</div>
      <nav class="nav-links" aria-label="Navegación principal">
        <a class="nav-link active" href="#catalogo"><span>▦</span> Catálogo</a>
        <a class="nav-link" href="#checkout"><span>🛒</span> Nueva venta</a>
        <a class="nav-link" href="#pedidos"><span>▤</span> Pedidos</a>
      </nav>
      <div class="sidebar-bottom">
        <div class="help-card"><span class="help-icon">✦</span><strong>Todo bajo control</strong><p>Ventas e inventario sincronizados en un solo lugar.</p></div>
        <div class="user-mini"><div class="avatar">AD</div><div><strong>Administración</strong><small>Cuenta de demostración</small></div></div>
      </div>
    </aside>

    <main class="main-content" id="inicio">
      <header class="topbar">
        <div><p class="eyebrow">PANEL DE CONTROL</p><h1>Hola, bienvenido 👋</h1><p class="subheading">Administra tus productos, ventas e inventario.</p></div>
        <div class="top-actions"><span class="api-indicator"><i></i><span id="api-status">Conectando...</span></span><button class="button button-primary" id="top-new-sale" type="button">＋ Nueva venta</button></div>
      </header>

      <section class="metrics" aria-label="Resumen de actividad">
        <article class="metric-card"><div class="metric-icon purple">▦</div><div><span>Productos activos</span><strong id="metric-products">—</strong><small>En el catálogo</small></div></article>
        <article class="metric-card"><div class="metric-icon green">✓</div><div><span>Unidades disponibles</span><strong id="metric-stock">—</strong><small>Stock actual</small></div></article>
        <article class="metric-card"><div class="metric-icon orange">▤</div><div><span>Pedidos registrados</span><strong id="metric-orders">—</strong><small>Ventas confirmadas</small></div></article>
      </section>

      <div class="workspace">
        <section class="catalog-section panel" id="catalogo">
          <div class="section-heading">
            <div><p class="eyebrow">INVENTARIO</p><h2>Catálogo de productos</h2><p class="section-description">Selecciona productos para agregarlos a una nueva venta.</p></div>
            <button class="button button-secondary" id="toggle-product-form" type="button">＋ Agregar producto</button>
          </div>
          <div class="toolbar"><label class="search-box"><span>⌕</span><input id="product-search" type="search" placeholder="Buscar por nombre o SKU..." aria-label="Buscar productos"></label><span class="results-count" id="product-count">0 productos</span></div>
          <div class="product-grid" id="product-grid" aria-live="polite"><div class="loading-state">Cargando catálogo...</div></div>
          <form class="new-product-form hidden" id="new-product-form">
            <div class="form-heading"><div><h3>Nuevo producto</h3><p>Completa los datos para añadirlo al inventario.</p></div><button type="button" class="icon-button" id="close-product-form" aria-label="Cerrar">×</button></div>
            <div class="form-grid">
              <label>Nombre<input name="name" required minlength="2" maxlength="100" placeholder="Ej. Base para monitor"></label>
              <label>SKU / Referencia<input name="sku" required minlength="2" maxlength="40" placeholder="BAS-007"></label>
              <label>Precio (COP)<input name="price" required type="number" min="0.01" step="0.01" placeholder="95000"></label>
              <label>Stock inicial<input name="stock" required type="number" min="0" step="1" placeholder="10"></label>
              <label class="full-field">Descripción<input name="description" maxlength="500" placeholder="Descripción breve del producto"></label>
            </div>
            <div class="form-footer"><span id="product-form-message" class="form-message"></span><button class="button button-primary" type="submit">Guardar producto</button></div>
          </form>
        </section>

        <aside class="checkout-panel panel" id="checkout">
          <div class="checkout-title"><div><p class="eyebrow">PUNTO DE VENTA</p><h2>Nueva venta</h2></div><span class="cart-count" id="cart-count">0</span></div>
          <label class="field-label" for="customer-select">Cliente</label>
          <select id="customer-select" class="form-control"><option value="">Cargando clientes...</option></select>
          <div id="customer-badge" class="customer-note">Selecciona un cliente para aplicar sus beneficios.</div>
          <div class="cart-heading"><strong>Tu carrito</strong><button id="clear-cart" class="text-button" type="button">Vaciar</button></div>
          <div class="cart-items" id="cart-items"><div class="empty-cart"><span>🛍️</span><strong>Tu carrito está vacío</strong><p>Agrega productos del catálogo para comenzar.</p></div></div>
          <div class="cart-totals"><div><span>Subtotal estimado</span><strong id="cart-subtotal">$ 0</strong></div><div class="discount-hint"><span>Descuentos automáticos</span><span>Se calculan al confirmar</span></div><div class="total-row"><span>Total estimado</span><strong id="cart-total">$ 0</strong></div></div>
          <div class="payment-section"><label class="field-label">Método de pago</label>
            <div class="payment-options">
              <label class="payment-option selected"><input type="radio" name="payment" value="tarjeta" checked><span class="payment-symbol">▰</span><span><strong>Tarjeta</strong><small>Crédito o débito</small></span></label>
              <label class="payment-option"><input type="radio" name="payment" value="paypal"><span class="payment-symbol paypal">P</span><span><strong>PayPal</strong><small>Billetera digital</small></span></label>
              <label class="payment-option"><input type="radio" name="payment" value="transferencia"><span class="payment-symbol">⇄</span><span><strong>Transferencia</strong><small>Bancaria</small></span></label>
            </div>
          </div>
          <button class="button button-primary confirm-button" id="confirm-sale" type="button" disabled>Confirmar venta <span>→</span></button>
          <p class="secure-note">✓ Pago simulado · No se realizan cobros reales</p>
          <div id="checkout-message" class="checkout-message" role="status" aria-live="polite"></div>
        </aside>
      </div>

      <section class="orders-panel panel" id="pedidos">
        <div class="section-heading"><div><p class="eyebrow">ACTIVIDAD RECIENTE</p><h2>Últimos pedidos</h2><p class="section-description">Consulta las ventas confirmadas y sus métodos de pago.</p></div><button class="button button-secondary" id="refresh-orders" type="button">↻ Actualizar</button></div>
        <div class="table-wrap"><table><thead><tr><th>Pedido</th><th>Cliente</th><th>Fecha</th><th>Pago</th><th>Estado</th><th class="align-right">Total</th></tr></thead><tbody id="orders-body"><tr><td colspan="6" class="table-empty">Aún no hay pedidos registrados.</td></tr></tbody></table></div>
      </section>
      <footer class="footer">Tienda Clara <span>·</span> Prototipo de gestión de ventas e inventario</footer>
    </main>
  </div>
  <div class="toast" id="toast" role="status" aria-live="polite"></div>
  <script src="/static/app.js" defer></script>
</body>
</html>
````

Justificación: Contiene la estructura semántica de la pantalla de administración, catálogo, carrito, formulario de producto y pedidos.

## Paso 12: app/static/styles.css

Crea el archivo: `app/static/styles.css`

Copia este código:

````css
:root{font-family:'DM Sans',sans-serif;color:#20243a;background:#f5f7fb;font-synthesis:none;text-rendering:optimizeLegibility;--ink:#20243a;--muted:#82889d;--line:#edf0f6;--purple:#6654d9;--purple-dark:#5140c3;--surface:#fff;--green:#1c9b70;--shadow:0 8px 28px rgba(32,36,58,.045)}*{box-sizing:border-box}html{scroll-behavior:smooth}body{margin:0;min-width:320px}.app-shell{min-height:100vh}.sidebar{width:244px;background:#fff;border-right:1px solid var(--line);position:fixed;inset:0 auto 0 0;padding:29px 18px 20px;display:flex;flex-direction:column;z-index:5}.brand{display:flex;align-items:center;gap:11px;text-decoration:none;color:var(--ink);padding:0 9px;margin-bottom:55px}.brand-mark{display:grid;place-items:center;width:39px;height:39px;border-radius:13px;background:linear-gradient(145deg,#806ff0,#5946cc);color:white;font:800 17px Manrope,sans-serif;letter-spacing:-2px}.brand strong{display:block;font:800 15px Manrope,sans-serif;letter-spacing:-.5px}.brand small{display:block;color:#969bad;font-size:10px;margin-top:2px}.side-label,.eyebrow{font-size:9px;font-weight:800;letter-spacing:1.25px;color:#a0a4b4}.side-label{padding:0 12px;margin-bottom:13px}.nav-links{display:grid;gap:7px}.nav-link{height:44px;border-radius:10px;display:flex;align-items:center;gap:12px;padding:0 13px;text-decoration:none;color:#7d8297;font-size:12px;font-weight:600;transition:.2s}.nav-link span{font-size:16px;width:18px;text-align:center}.nav-link:hover,.nav-link.active{background:#f0edff;color:var(--purple)}.sidebar-bottom{margin-top:auto}.help-card{background:#f7f5ff;padding:17px 15px;border-radius:13px;margin-bottom:20px}.help-icon{display:grid;place-items:center;width:27px;height:27px;background:#e9e4ff;border-radius:9px;color:var(--purple);margin-bottom:11px}.help-card strong{font:700 11px Manrope}.help-card p{font-size:10px;line-height:1.55;color:#85899b;margin:6px 0 0}.user-mini{display:flex;align-items:center;gap:10px;border-top:1px solid var(--line);padding:17px 5px 0}.avatar{width:34px;height:34px;display:grid;place-items:center;border-radius:50%;background:#eeeaff;color:#6958d8;font-size:10px;font-weight:800}.user-mini strong,.user-mini small{display:block}.user-mini strong{font-size:10px}.user-mini small{font-size:9px;color:var(--muted);margin-top:3px}.main-content{margin-left:244px;padding:38px clamp(22px,4vw,58px) 22px;max-width:1700px}.topbar{display:flex;justify-content:space-between;align-items:center;gap:20px;margin-bottom:28px}.topbar .eyebrow{margin:0 0 9px}.topbar h1{font:800 clamp(22px,2.5vw,29px) Manrope,sans-serif;letter-spacing:-1.15px;margin:0}.subheading,.section-description{font-size:11px;color:var(--muted);margin:7px 0 0}.top-actions{display:flex;gap:16px;align-items:center}.api-indicator{font-size:10px;color:#8b90a2;display:flex;align-items:center;gap:7px;white-space:nowrap}.api-indicator i{width:7px;height:7px;border-radius:50%;background:#e7a23a}.api-indicator.online i{background:#23b77e;box-shadow:0 0 0 3px #e3f7ef}.button{border:0;border-radius:9px;min-height:38px;padding:0 15px;font:700 10px 'DM Sans',sans-serif;cursor:pointer;transition:transform .15s,background .15s}.button:hover:not(:disabled){transform:translateY(-1px)}.button-primary{background:var(--purple);color:white;box-shadow:0 4px 10px rgba(102,84,217,.15)}.button-primary:hover:not(:disabled){background:var(--purple-dark)}.button:disabled{opacity:.45;cursor:not-allowed;box-shadow:none}.button-secondary{background:#f2f1fb;color:var(--purple)}.metrics{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:16px;margin-bottom:22px}.metric-card{background:white;border:1px solid #f0f1f6;border-radius:13px;padding:17px 19px;display:flex;align-items:center;gap:14px;box-shadow:var(--shadow)}.metric-icon{width:38px;height:38px;border-radius:11px;display:grid;place-items:center;font-size:16px}.metric-icon.purple{color:#6958d8;background:#f0edff}.metric-icon.green{color:#219b70;background:#e7f7f0}.metric-icon.orange{color:#dd9540;background:#fff4e6}.metric-card span,.metric-card strong,.metric-card small{display:block}.metric-card span{font-size:10px;color:#8c91a3}.metric-card strong{font:800 21px Manrope;margin:3px 0 1px;letter-spacing:-.7px}.metric-card small{font-size:9px;color:#b0b4c1}.workspace{display:grid;grid-template-columns:minmax(0,1fr) 330px;gap:18px;align-items:start}.panel{background:white;border:1px solid #eff0f5;border-radius:14px;box-shadow:var(--shadow)}.catalog-section{padding:23px 22px;min-width:0}.section-heading{display:flex;justify-content:space-between;align-items:center;gap:16px}.section-heading .eyebrow,.checkout-title .eyebrow{margin:0 0 6px}.section-heading h2,.checkout-title h2{font:800 17px Manrope;letter-spacing:-.55px;margin:0}.section-description{font-size:10px}.toolbar{display:flex;align-items:center;gap:12px;margin:22px 0 15px}.search-box{height:37px;border:1px solid #eceef4;border-radius:8px;display:flex;align-items:center;gap:8px;padding:0 11px;flex:1;max-width:390px;color:#a2a6b6}.search-box span{font-size:19px}.search-box input{border:0;outline:0;width:100%;font:10px 'DM Sans';color:var(--ink)}.search-box:focus-within{border-color:#aaa0ed}.results-count{font-size:9px;color:#a0a4b4;white-space:nowrap}.product-grid{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:11px}.product-card{border:1px solid #eff0f5;border-radius:11px;padding:13px;min-width:0;transition:.2s}.product-card:hover{border-color:#d9d3ff;box-shadow:0 5px 17px rgba(75,58,170,.06)}.product-visual{height:83px;border-radius:8px;background:linear-gradient(135deg,#f7f6ff,#f0f3fb);display:grid;place-items:center;font-size:32px;margin-bottom:11px;position:relative}.stock-pill{position:absolute;right:7px;top:7px;border-radius:20px;background:white;padding:4px 7px;font-size:8px;color:#6d7287;font-weight:700}.stock-pill.low{color:#d17c28;background:#fff5e8}.stock-pill.out{color:#d05e65;background:#fff0f0}.product-card h3{font-size:10px;margin:0 0 4px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}.product-card .sku{font-size:8px;color:#a5a9b8}.product-bottom{display:flex;align-items:center;justify-content:space-between;gap:5px;margin-top:11px}.product-management{display:flex;justify-content:flex-end;margin-top:5px}.stock-edit-button{border:0;background:transparent;color:#999db0;font:600 8px 'DM Sans';padding:3px 0;cursor:pointer}.stock-edit-button:hover{color:var(--purple)}.product-price{font:800 12px Manrope;letter-spacing:-.3px;white-space:nowrap}.add-button{width:27px;height:27px;border:0;border-radius:8px;background:#f0edff;color:var(--purple);font-size:17px;cursor:pointer}.add-button:hover{background:var(--purple);color:#fff}.add-button:disabled{opacity:.35;cursor:not-allowed}.loading-state,.empty-results{grid-column:1/-1;text-align:center;padding:42px 10px;color:#a0a4b4;font-size:11px}.new-product-form{margin-top:22px;padding:17px;border-radius:11px;background:#faf9ff;border:1px solid #efedfc}.hidden{display:none!important}.form-heading{display:flex;justify-content:space-between;align-items:start;margin-bottom:14px}.form-heading h3{font:800 13px Manrope;margin:0}.form-heading p{font-size:9px;color:var(--muted);margin:4px 0 0}.icon-button{border:0;background:transparent;font-size:22px;color:#999;cursor:pointer}.form-grid{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:11px}.form-grid label,.field-label{display:grid;gap:6px;font-size:9px;font-weight:700;color:#777d91}.form-grid input,.form-control{width:100%;height:35px;border:1px solid #e9eaf1;border-radius:7px;background:white;padding:0 9px;outline:0;font:10px 'DM Sans';color:var(--ink)}.form-grid input:focus,.form-control:focus{border-color:#a79bed}.full-field{grid-column:1/-1}.form-footer{display:flex;justify-content:space-between;align-items:center;margin-top:13px;gap:10px}.form-message{font-size:9px;color:#d05e65}.checkout-panel{padding:21px 18px;position:sticky;top:18px}.checkout-title{display:flex;align-items:center;justify-content:space-between;margin-bottom:19px}.cart-count{width:25px;height:25px;border-radius:8px;display:grid;place-items:center;background:#f0edff;color:var(--purple);font-size:10px;font-weight:800}.field-label{margin-bottom:7px}.form-control{height:39px;font-size:10px}.customer-note{height:28px;padding-top:8px;font-size:9px;color:#a0a4b4}.customer-note.premium{color:#8b6bce}.cart-heading{display:flex;align-items:center;justify-content:space-between;border-top:1px solid var(--line);padding-top:16px;margin-top:7px}.cart-heading strong{font-size:10px}.text-button{border:0;background:none;color:var(--purple);font-size:9px;font-weight:700;cursor:pointer}.cart-items{max-height:238px;overflow:auto;margin:10px 0}.empty-cart{min-height:130px;display:flex;flex-direction:column;align-items:center;justify-content:center;text-align:center;color:#a6a9b7}.empty-cart span{font-size:25px;margin-bottom:7px}.empty-cart strong{font-size:10px;color:#777d91}.empty-cart p{font-size:9px;margin:5px 0}.cart-line{display:grid;grid-template-columns:minmax(0,1fr) auto;gap:8px;padding:10px 0;border-bottom:1px solid #f1f2f6}.cart-line-name{font-size:9px;font-weight:700;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}.cart-line-price{font-size:9px;color:#9297a8;margin-top:3px}.quantity-control{display:flex;align-items:center;gap:6px}.quantity-control button{width:20px;height:20px;border:1px solid #ececf2;border-radius:6px;background:#fff;color:#777;cursor:pointer}.quantity-control span{font-size:9px;min-width:9px;text-align:center}.cart-totals{border-top:1px solid var(--line);padding-top:13px;display:grid;gap:10px}.cart-totals>div{display:flex;justify-content:space-between;gap:8px;font-size:9px;color:#858a9c}.cart-totals strong{font-size:10px;color:#43485d}.discount-hint span:last-child{font-size:8px;color:#a5a8b6}.cart-totals .total-row{border-top:1px dashed #e9eaf0;padding-top:11px;align-items:center}.total-row span{font-weight:800;color:#34394e}.total-row strong{font:800 17px Manrope;color:var(--purple)}.payment-section{margin-top:18px}.payment-options{display:grid;gap:7px}.payment-option{display:flex;align-items:center;gap:9px;padding:8px;border:1px solid #eceef4;border-radius:8px;cursor:pointer;transition:.15s}.payment-option.selected{border-color:#b9b0f3;background:#faf9ff}.payment-option input{accent-color:var(--purple);margin:0}.payment-symbol{width:25px;height:25px;border-radius:7px;background:#f0edff;color:var(--purple);display:grid;place-items:center;font-size:12px;font-weight:800}.payment-symbol.paypal{font:bold 15px Arial}.payment-option strong,.payment-option small{display:block}.payment-option strong{font-size:9px}.payment-option small{font-size:8px;color:#999eae;margin-top:2px}.confirm-button{width:100%;height:42px;margin-top:17px;display:flex;justify-content:center;align-items:center;gap:12px}.confirm-button span{font-size:14px}.secure-note{text-align:center;font-size:8px;color:#9ba0af;margin:9px 0 0}.checkout-message{font-size:9px;line-height:1.5;margin-top:10px}.checkout-message.success{color:#16845e;background:#eaf8f2;padding:9px;border-radius:7px}.checkout-message.error{color:#bc5158;background:#fff0f0;padding:9px;border-radius:7px}.orders-panel{margin-top:19px;padding:22px}.table-wrap{overflow:auto;margin-top:18px}table{width:100%;border-collapse:collapse;text-align:left;white-space:nowrap}th{font-size:8px;color:#a0a4b4;font-weight:700;letter-spacing:.35px;padding:0 12px 11px;border-bottom:1px solid var(--line)}td{font-size:9px;color:#696f83;padding:13px 12px;border-bottom:1px solid #f3f4f7}tbody tr:last-child td{border-bottom:0}td:first-child{font-weight:800;color:#41465a}.align-right{text-align:right}.status-pill{background:#e8f7f0;color:#18875f;border-radius:20px;padding:5px 8px;font-size:8px;font-weight:700}.payment-tag{display:inline-flex;align-items:center;gap:5px}.table-empty{text-align:center;padding:25px;color:#a0a4b4}.footer{padding:22px 0 5px;text-align:center;font-size:9px;color:#a7abba}.footer span{padding:0 5px}.toast{position:fixed;right:25px;bottom:25px;background:#292d43;color:white;padding:12px 17px;border-radius:9px;font-size:10px;box-shadow:0 9px 25px #20243a26;opacity:0;transform:translateY(10px);pointer-events:none;transition:.25s;z-index:10}.toast.show{opacity:1;transform:translateY(0)}
@media(max-width:1120px){.workspace{grid-template-columns:minmax(0,1fr) 300px}.main-content{padding-left:27px;padding-right:27px}.sidebar{width:215px}.main-content{margin-left:215px}}
@media(max-width:850px){.sidebar{width:65px;padding:20px 9px}.brand{padding:0;margin:0 0 42px;justify-content:center}.brand>span:last-child,.side-label,.nav-link:not(.active){display:none}.nav-link{justify-content:center;padding:0;font-size:0}.nav-link span{font-size:18px}.sidebar-bottom .help-card,.user-mini>div:not(.avatar){display:none}.user-mini{justify-content:center;padding-top:14px}.main-content{margin-left:65px}.workspace{grid-template-columns:1fr}.checkout-panel{position:static;grid-row:1}.checkout-panel .payment-options{grid-template-columns:repeat(3,minmax(0,1fr))}.payment-option{gap:5px;padding:7px}.checkout-panel .cart-items{max-height:180px}}
@media(max-width:600px){.main-content{padding:25px 14px 18px}.topbar{align-items:flex-start}.topbar h1{font-size:22px}.top-actions{flex-direction:column-reverse;align-items:flex-end;gap:8px}.top-actions .button{font-size:9px;padding:0 10px}.metrics{gap:7px}.metric-card{padding:11px 8px;gap:7px;align-items:flex-start;flex-direction:column}.metric-icon{width:29px;height:29px;font-size:13px}.metric-card span{font-size:8px}.metric-card strong{font-size:17px}.metric-card small{font-size:8px}.catalog-section,.orders-panel{padding:16px 13px}.section-heading{align-items:flex-start}.section-heading h2{font-size:14px}.section-heading .button{font-size:8px;padding:0 9px;white-space:nowrap}.section-description{font-size:9px}.product-grid{gap:8px}.product-card{padding:9px}.product-visual{height:70px}.product-card h3{font-size:9px}.product-price{font-size:10px}.checkout-panel{padding:17px 13px}.checkout-panel .payment-options{grid-template-columns:1fr}.payment-option{padding:8px}.form-grid{grid-template-columns:1fr}.full-field{grid-column:auto}.orders-panel .section-heading{align-items:center}.table-wrap{margin-top:14px}th,td{padding-left:8px;padding-right:8px}.toast{left:14px;right:14px;bottom:14px;text-align:center}}
````

Justificación: Define una interfaz responsive con panel lateral, métricas, tarjetas de producto, checkout y estados visuales.

## Paso 13: app/static/app.js

Crea el archivo: `app/static/app.js`

Copia este código:

````javascript
const state = {
  products: [],
  customers: [],
  cart: new Map(),
  orders: [],
};

const $ = (selector) => document.querySelector(selector);
const currency = new Intl.NumberFormat('es-CO', {
  style: 'currency', currency: 'COP', maximumFractionDigits: 0,
});
const money = (value) => currency.format(Number(value || 0));
const productIcons = ['🎧', '⌨️', '🖱️', '💻', '📷', '🔊', '🖥️', '🎮', '📱', '🔌'];

async function api(path, options = {}) {
  const response = await fetch(path, {
    headers: { 'Content-Type': 'application/json', ...(options.headers || {}) },
    ...options,
  });
  const data = await response.json().catch(() => ({}));
  if (!response.ok) {
    const detail = data.detail || data.message || 'No fue posible completar la operación.';
    throw new Error(typeof detail === 'string' ? detail : 'Revisa los datos ingresados.');
  }
  return data;
}

function showToast(message) {
  const toast = $('#toast');
  toast.textContent = message;
  toast.classList.add('show');
  window.clearTimeout(showToast.timer);
  showToast.timer = window.setTimeout(() => toast.classList.remove('show'), 2600);
}

function setCheckoutMessage(message = '', type = '') {
  const element = $('#checkout-message');
  element.textContent = message;
  element.className = `checkout-message ${type}`.trim();
}

function renderProducts() {
  const term = $('#product-search').value.trim().toLocaleLowerCase('es');
  const filtered = state.products.filter((product) =>
    `${product.name} ${product.sku}`.toLocaleLowerCase('es').includes(term),
  );
  $('#product-count').textContent = `${filtered.length} producto${filtered.length === 1 ? '' : 's'}`;
  $('#metric-products').textContent = state.products.length;
  $('#metric-stock').textContent = state.products.reduce((sum, product) => sum + product.stock, 0);

  const grid = $('#product-grid');
  if (!filtered.length) {
    grid.innerHTML = '<div class="empty-results">No encontramos productos con esa búsqueda.</div>';
    return;
  }
  grid.innerHTML = filtered.map((product) => {
    const index = Math.max(0, state.products.findIndex((item) => item.id === product.id));
    const icon = productIcons[index % productIcons.length];
    const stockClass = product.stock === 0 ? 'out' : product.stock <= 5 ? 'low' : '';
    const stockText = product.stock === 0 ? 'Agotado' : `${product.stock} disp.`;
    return `
      <article class="product-card">
        <div class="product-visual"><span>${icon}</span><span class="stock-pill ${stockClass}">${stockText}</span></div>
        <h3 title="${escapeHtml(product.name)}">${escapeHtml(product.name)}</h3>
        <div class="sku">SKU: ${escapeHtml(product.sku)}</div>
        <div class="product-bottom"><strong class="product-price">${money(product.price)}</strong>
          <button class="add-button" type="button" data-add="${product.id}" aria-label="Agregar ${escapeHtml(product.name)}" ${product.stock < 1 ? 'disabled' : ''}>+</button>
        </div>
        <div class="product-management"><button class="stock-edit-button" type="button" data-stock="${product.id}">Ajustar stock</button></div>
      </article>`;
  }).join('');
}

function renderCustomers() {
  const select = $('#customer-select');
  select.innerHTML = '<option value="">Selecciona un cliente</option>' + state.customers.map((customer) =>
    `<option value="${customer.id}">${escapeHtml(customer.name)}${customer.is_premium ? ' · Premium' : ''}</option>`,
  ).join('');
  if (state.customers.length) select.value = String(state.customers[0].id);
  updateCustomerBadge();
}

function selectedCustomer() {
  return state.customers.find((customer) => customer.id === Number($('#customer-select').value));
}

function updateCustomerBadge() {
  const customer = selectedCustomer();
  const badge = $('#customer-badge');
  if (!customer) {
    badge.textContent = 'Selecciona un cliente para aplicar sus beneficios.';
    badge.className = 'customer-note';
  } else if (customer.is_premium) {
    badge.textContent = '✦ Cliente premium · 5% de descuento automático';
    badge.className = 'customer-note premium';
  } else {
    badge.textContent = `Compra para ${customer.email}`;
    badge.className = 'customer-note';
  }
}

function renderCart() {
  const entries = [...state.cart.values()];
  const units = entries.reduce((sum, item) => sum + item.quantity, 0);
  const subtotal = entries.reduce((sum, item) => sum + item.price * item.quantity, 0);
  $('#cart-count').textContent = units;
  $('#cart-subtotal').textContent = money(subtotal);
  $('#cart-total').textContent = money(subtotal);
  $('#confirm-sale').disabled = entries.length === 0 || !$('#customer-select').value;
  const container = $('#cart-items');
  if (!entries.length) {
    container.innerHTML = '<div class="empty-cart"><span>🛍️</span><strong>Tu carrito está vacío</strong><p>Agrega productos del catálogo para comenzar.</p></div>';
    return;
  }
  container.innerHTML = entries.map((item) => `
    <div class="cart-line">
      <div><div class="cart-line-name">${escapeHtml(item.name)}</div><div class="cart-line-price">${money(item.price)} · ${money(item.price * item.quantity)}</div></div>
      <div class="quantity-control"><button type="button" data-minus="${item.id}" aria-label="Reducir cantidad">−</button><span>${item.quantity}</span><button type="button" data-plus="${item.id}" aria-label="Aumentar cantidad" ${item.quantity >= item.stock ? 'disabled' : ''}>+</button></div>
    </div>`).join('');
}

function renderOrders() {
  $('#metric-orders').textContent = state.orders.length;
  const body = $('#orders-body');
  if (!state.orders.length) {
    body.innerHTML = '<tr><td colspan="6" class="table-empty">Aún no hay pedidos registrados.</td></tr>';
    return;
  }
  body.innerHTML = state.orders.map((order) => {
    const date = new Date(order.created_at.replace(' ', 'T'));
    const dateLabel = Number.isNaN(date.getTime()) ? order.created_at : date.toLocaleString('es-CO', { dateStyle: 'medium', timeStyle: 'short' });
    const method = { tarjeta: 'Tarjeta', paypal: 'PayPal', transferencia: 'Transferencia' }[order.payment_method] || order.payment_method;
    return `<tr><td>${escapeHtml(order.order_number)}</td><td>${escapeHtml(order.customer)}</td><td>${escapeHtml(dateLabel)}</td><td><span class="payment-tag">${method}</span></td><td><span class="status-pill">Aprobado</span></td><td class="align-right"><strong>${money(order.total)}</strong></td></tr>`;
  }).join('');
}

async function loadProducts() {
  state.products = await api('/api/products');
  renderProducts();
}

async function loadOrders() {
  state.orders = await api('/api/orders?limit=30');
  renderOrders();
}

function escapeHtml(value) {
  return String(value).replace(/[&<>"']/g, (character) => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;',
  })[character]);
}

function addToCart(productId) {
  const product = state.products.find((item) => item.id === productId);
  if (!product || product.stock < 1) return;
  const existing = state.cart.get(productId);
  if (existing && existing.quantity >= product.stock) {
    showToast(`Solo hay ${product.stock} unidades disponibles.`);
    return;
  }
  state.cart.set(productId, {
    id: product.id, name: product.name, price: product.price,
    stock: product.stock, quantity: (existing?.quantity || 0) + 1,
  });
  renderCart();
  setCheckoutMessage();
}

function changeQuantity(productId, delta) {
  const item = state.cart.get(productId);
  if (!item) return;
  const next = item.quantity + delta;
  if (next <= 0) state.cart.delete(productId);
  else if (next <= item.stock) item.quantity = next;
  else showToast(`Stock máximo disponible: ${item.stock}.`);
  renderCart();
}

async function confirmSale() {
  const items = [...state.cart.values()].map((item) => ({ product_id: item.id, quantity: item.quantity }));
  if (!items.length) return;
  const button = $('#confirm-sale');
  button.disabled = true;
  button.textContent = 'Procesando...';
  setCheckoutMessage();
  try {
    const paymentMethod = document.querySelector('input[name="payment"]:checked').value;
    const order = await api('/api/orders', {
      method: 'POST',
      body: JSON.stringify({ customer_id: Number($('#customer-select').value), items, payment_method: paymentMethod }),
    });
    const discountText = order.discounts.length
      ? order.discounts.map((discount) => `${discount.label}: -${money(discount.amount_cents / 100)}`).join(' · ')
      : 'No se aplicaron descuentos en esta compra.';
    setCheckoutMessage(`¡Venta confirmada! ${order.order_number}. Total: ${money(order.total)}. ${discountText} Referencia: ${order.payment.transaction_ref}.`, 'success');
    state.cart.clear();
    await Promise.all([loadProducts(), loadOrders()]);
    renderCart();
    showToast('Venta registrada e inventario actualizado.');
  } catch (error) {
    setCheckoutMessage(error.message, 'error');
    await loadProducts();
  } finally {
    button.innerHTML = 'Confirmar venta <span>→</span>';
    renderCart();
  }
}

async function createProduct(event) {
  event.preventDefault();
  const form = event.currentTarget;
  const message = $('#product-form-message');
  const data = Object.fromEntries(new FormData(form).entries());
  data.price = Number(data.price);
  data.stock = Number(data.stock);
  try {
    await api('/api/products', { method: 'POST', body: JSON.stringify(data) });
    form.reset();
    form.classList.add('hidden');
    await loadProducts();
    showToast('Producto agregado al catálogo.');
  } catch (error) {
    message.textContent = error.message;
  }
}

function setupEvents() {
  $('#product-grid').addEventListener('click', async (event) => {
    const stockButton = event.target.closest('[data-stock]');
    if (stockButton) {
      const productId = Number(stockButton.dataset.stock);
      const product = state.products.find((item) => item.id === productId);
      if (!product) return;
      const value = window.prompt(`Nuevo stock para ${product.name}:`, String(product.stock));
      if (value === null) return;
      if (!/^\d+$/.test(value.trim()) || Number(value) > 100000) {
        showToast('Ingresa un número entero entre 0 y 100000.');
        return;
      }
      try {
        const updated = await api(`/api/products/${productId}`, {
          method: 'PATCH', body: JSON.stringify({ stock: Number(value) }),
        });
        state.products = state.products.map((item) => item.id === productId ? updated : item);
        const cartItem = state.cart.get(productId);
        if (cartItem) {
          cartItem.stock = updated.stock;
          if (cartItem.quantity > updated.stock) {
            if (updated.stock === 0) state.cart.delete(productId);
            else cartItem.quantity = updated.stock;
          }
        }
        renderProducts();
        renderCart();
        showToast('Existencias actualizadas.');
      } catch (error) {
        showToast(error.message);
      }
      return;
    }
    const button = event.target.closest('[data-add]');
    if (button) addToCart(Number(button.dataset.add));
  });
  $('#cart-items').addEventListener('click', (event) => {
    const minus = event.target.closest('[data-minus]');
    const plus = event.target.closest('[data-plus]');
    if (minus) changeQuantity(Number(minus.dataset.minus), -1);
    if (plus) changeQuantity(Number(plus.dataset.plus), 1);
  });
  $('#product-search').addEventListener('input', renderProducts);
  $('#customer-select').addEventListener('change', () => { updateCustomerBadge(); renderCart(); });
  $('#clear-cart').addEventListener('click', () => { state.cart.clear(); renderCart(); setCheckoutMessage(); });
  $('#confirm-sale').addEventListener('click', confirmSale);
  $('#refresh-orders').addEventListener('click', () => loadOrders().then(() => showToast('Pedidos actualizados.')));
  $('#toggle-product-form').addEventListener('click', () => $('#new-product-form').classList.toggle('hidden'));
  $('#close-product-form').addEventListener('click', () => $('#new-product-form').classList.add('hidden'));
  $('#new-product-form').addEventListener('submit', createProduct);
  $('#top-new-sale').addEventListener('click', () => $('#checkout').scrollIntoView({ behavior: 'smooth' }));
  document.querySelectorAll('input[name="payment"]').forEach((input) => input.addEventListener('change', () => {
    document.querySelectorAll('.payment-option').forEach((option) => option.classList.toggle('selected', option.querySelector('input').checked));
  }));
}

async function initialize() {
  setupEvents();
  try {
    const [health, products, customers, orders] = await Promise.all([
      api('/api/health'), api('/api/products'), api('/api/customers'), api('/api/orders?limit=30'),
    ]);
    state.products = products;
    state.customers = customers;
    state.orders = orders;
    $('#api-status').textContent = health.status === 'ok' ? 'Sistema conectado' : 'Estado desconocido';
    $('.api-indicator').classList.add('online');
    renderProducts();
    renderCustomers();
    renderCart();
    renderOrders();
  } catch (error) {
    $('#api-status').textContent = 'Sin conexión';
    $('#product-grid').innerHTML = `<div class="empty-results">No fue posible conectar con el servidor. ${escapeHtml(error.message)}<br>Verifica que la API esté iniciada y recarga la página.</div>`;
  }
}

document.addEventListener('DOMContentLoaded', initialize);
````

Justificación: Conecta la interfaz con la API y gestiona catálogo, búsqueda, carrito, clientes, stock, pagos y pedidos.

## Paso 14: tests/__init__.py

Crea el archivo: `tests/__init__.py`

Copia este código:

````python
"""Pruebas automatizadas del prototipo."""
````

Justificación: Marca tests como paquete de pruebas Python.

## Paso 15: tests/test_discounts.py

Crea el archivo: `tests/test_discounts.py`

Copia este código:

````python
import unittest
from datetime import date

from app.discounts import calculate_discounts


class DiscountTests(unittest.TestCase):
    def test_combines_volume_premium_and_holiday_discounts(self):
        result = calculate_discounts(
            subtotal_cents=10000,
            item_count=5,
            is_premium=True,
            today=date(2026, 12, 25),
            holiday_dates={"12-25"},
        )
        self.assertEqual([item["code"] for item in result["discounts"]], ["VOLUMEN", "PREMIUM", "FESTIVO"])
        self.assertEqual(result["discount_total_cents"], 1878)
        self.assertEqual(result["total_cents"], 8122)

    def test_regular_customer_on_non_holiday_gets_no_discount(self):
        result = calculate_discounts(
            subtotal_cents=259900,
            item_count=1,
            is_premium=False,
            today=date(2026, 3, 3),
            holiday_dates=set(),
        )
        self.assertEqual(result["discounts"], [])
        self.assertEqual(result["discount_total_cents"], 0)
        self.assertEqual(result["total_cents"], 259900)

    def test_volume_ten_units_uses_ten_percent_tier(self):
        result = calculate_discounts(
            subtotal_cents=10000,
            item_count=10,
            is_premium=False,
            today=date(2026, 3, 3),
            holiday_dates=set(),
        )
        self.assertEqual(result["discounts"][0]["percentage"], 10)
        self.assertEqual(result["total_cents"], 9000)


if __name__ == "__main__":
    unittest.main()
````

Justificación: Verifica descuentos por volumen, premium y día festivo, así como casos sin descuentos.

## Paso 16: tests/test_inventory_orders.py

Crea el archivo: `tests/test_inventory_orders.py`

Copia este código:

````python
import tempfile
import unittest
from pathlib import Path

from app.database import connect, init_db
from app.services import DomainError, StoreService


class InventoryOrderTests(unittest.TestCase):
    def setUp(self):
        self.temp_dir = tempfile.TemporaryDirectory()
        self.db_path = Path(self.temp_dir.name) / "test_store.db"
        init_db(self.db_path)
        self.store = StoreService(self.db_path)

    def tearDown(self):
        self.temp_dir.cleanup()

    def get_stock(self, product_id=1):
        connection = connect(self.db_path)
        try:
            return connection.execute("SELECT stock FROM products WHERE id = ?", (product_id,)).fetchone()["stock"]
        finally:
            connection.close()

    def test_approved_sale_decreases_inventory(self):
        initial_stock = self.get_stock()
        order = self.store.create_order(
            customer_id=1,
            items=[{"product_id": 1, "quantity": 2}],
            payment_method="tarjeta",
        )
        self.assertEqual(order["payment_status"], "aprobado")
        self.assertEqual(self.get_stock(), initial_stock - 2)
        self.assertGreater(order["total"], 0)

    def test_insufficient_stock_rejects_order_without_changing_stock(self):
        initial_stock = self.get_stock()
        with self.assertRaises(DomainError) as error:
            self.store.create_order(
                customer_id=1,
                items=[{"product_id": 1, "quantity": initial_stock + 1}],
                payment_method="paypal",
            )
        self.assertEqual(error.exception.status_code, 409)
        self.assertEqual(self.get_stock(), initial_stock)

    def test_transfer_payment_is_simulated_and_order_is_saved(self):
        order = self.store.create_order(
            customer_id=2,
            items=[{"product_id": 3, "quantity": 1}],
            payment_method="transferencia",
        )
        self.assertEqual(order["payment"]["method"], "transferencia")
        self.assertTrue(order["payment"]["transaction_ref"].startswith("SIM-TRANSFERENCIA-"))
        self.assertEqual(len(self.store.list_orders()), 1)


if __name__ == "__main__":
    unittest.main()
````

Justificación: Verifica que una venta aprobada reduzca stock, que el exceso de demanda no lo modifique y que se registren pagos simulados.

## Paso 17: README.md

Crea el archivo: `README.md`

Copia este código:

````markdown
# Tienda Clara — prototipo de ventas e inventario

Aplicación web funcional en español con API REST, SQLite y una interfaz adaptable. Incluye catálogo, alta de productos, carrito, confirmación de ventas, descuentos acumulables, tres medios de pago simulados e historial de pedidos.

## Requisitos

- Python 3.10 o superior.
- `pip`.
- Un navegador moderno.

## Puesta en marcha

```bash
python -m venv .venv
```

Activar el entorno:

- Windows PowerShell: `.venv\Scripts\Activate.ps1`
- macOS/Linux: `source .venv/bin/activate`

Instalar dependencias e iniciar:

```bash
pip install -r requirements.txt
uvicorn app.main:app --reload
```

Abrir <http://127.0.0.1:8000>. La documentación interactiva de la API está en <http://127.0.0.1:8000/docs>.

Puedes copiar `.env.example` como `.env` y ajustar las fechas promocionales. La aplicación carga ese archivo automáticamente. La primera ejecución crea `data/store.db` e inserta productos y clientes de demostración. La base de datos persiste entre reinicios. En el catálogo puedes crear productos y usar **Ajustar stock** en cada tarjeta para corregir sus existencias.

## Ejecutar pruebas

Desde la raíz del proyecto:

```bash
python -m unittest discover -s tests -v
```

Las pruebas crean bases SQLite temporales, por lo que no modifican el inventario de demostración.

## Reglas incluidas

- **Volumen:** 5% por 5–9 unidades y 10% por 10 o más unidades.
- **Cliente premium:** 5% adicional.
- **Día festivo/promocional:** 10% adicional.
- Los descuentos se aplican secuencialmente sobre el saldo restante y se redondean al peso/centavo más cercano de la moneda almacenada.
- Las fechas configuradas se aceptan como `MM-DD` o `YYYY-MM-DD`. Se pueden establecer con `HOLIDAY_DATES`; revisa `.env.example`.
- La venta y el descuento de inventario ocurren en una transacción SQLite `BEGIN IMMEDIATE`. Si cualquier producto no tiene stock suficiente, se revierte la operación completa.
- Los pagos de tarjeta, PayPal y transferencia son **simulaciones**: no se capturan datos bancarios ni se mueve dinero real.

## API principal

| Método | Ruta | Función |
|---|---|---|
| GET | `/api/health` | Estado del servicio |
| GET | `/api/products` | Catálogo activo y existencias |
| POST | `/api/products` | Crear producto |
| PATCH | `/api/products/{id}` | Actualizar datos o stock |
| GET | `/api/customers` | Clientes de demostración |
| POST | `/api/orders` | Confirmar venta y descontar stock |
| GET | `/api/orders` | Historial de ventas |

## Alcance y seguridad

Este proyecto es un prototipo local, no un sistema listo para producción. Antes de exponerlo en internet se deben añadir autenticación y autorización, protección CSRF según el esquema de despliegue, límites de uso, auditoría, copias de seguridad, gestión de secretos, controles antifraude y una integración real con un proveedor de pagos. Los endpoints administrativos de productos no tienen autenticación en esta versión.
````

Justificación: Ofrece instrucciones completas de instalación, arranque, pruebas, reglas comerciales y alcance de seguridad.
