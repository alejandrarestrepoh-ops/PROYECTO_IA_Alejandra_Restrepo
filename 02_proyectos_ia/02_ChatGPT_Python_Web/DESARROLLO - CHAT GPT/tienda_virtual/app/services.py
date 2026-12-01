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
