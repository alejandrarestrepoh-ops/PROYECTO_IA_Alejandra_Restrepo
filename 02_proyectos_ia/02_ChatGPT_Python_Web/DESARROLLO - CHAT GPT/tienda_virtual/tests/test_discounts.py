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
