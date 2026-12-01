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
