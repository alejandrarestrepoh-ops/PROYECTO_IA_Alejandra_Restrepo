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
