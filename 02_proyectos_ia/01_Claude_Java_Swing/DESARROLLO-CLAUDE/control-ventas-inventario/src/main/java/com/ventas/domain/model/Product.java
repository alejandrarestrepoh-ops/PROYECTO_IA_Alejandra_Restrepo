package com.ventas.domain.model;

import com.ventas.domain.exception.InsufficientStockException;
import com.ventas.domain.exception.ValidationException;

/**
 * Producto del inventario (tabla PRODUCTO del modelo ER).
 * Es la única clase que muta el stock y protege la invariante: {@code stock >= 0} siempre.
 */
public final class Product {

    private static final int MAX_STOCK = 1_000_000;

    private final String id;
    private final String name;
    private final Money price;
    private final int reorderLevel;
    private int stock;

    public Product(String id, String name, Money price, int stock, int reorderLevel) {
        this.id = Require.text(id, "el código del producto");
        this.name = Require.text(name, "el nombre del producto");
        this.price = requirePositive(price, name);
        this.stock = Require.nonNegative(stock, "El stock");
        this.reorderLevel = Require.nonNegative(reorderLevel, "El punto de reposición");
    }

    /**
     * Descuenta unidades. Precondición: 0 &lt; quantity &le; stock.
     *
     * @throws InsufficientStockException si quantity supera el stock (el saldo nunca queda negativo)
     */
    public void decreaseStock(int quantity) {
        requirePositive(quantity);
        if (quantity > stock) {
            throw new InsufficientStockException(name, stock, quantity);
        }
        stock -= quantity;
    }

    /** Ingresa mercancía. Precondición: quantity &gt; 0 y stock resultante &le; capacidad máxima. */
    public void increaseStock(int quantity) {
        requirePositive(quantity);
        if ((long) stock + quantity > MAX_STOCK) {
            throw new ValidationException("El stock de «" + name + "» no puede superar " + MAX_STOCK + " unidades.");
        }
        stock += quantity;
    }

    public StockLevel stockLevel() {
        if (stock == 0) {
            return StockLevel.OUT_OF_STOCK;
        }
        return stock <= reorderLevel ? StockLevel.LOW : StockLevel.AVAILABLE;
    }

    /** Copia defensiva: los repositorios nunca comparten instancias mutables con quien las consulta. */
    public Product copy() {
        return new Product(id, name, price, stock, reorderLevel);
    }

    public String id() {
        return id;
    }

    public String name() {
        return name;
    }

    public Money price() {
        return price;
    }

    public int stock() {
        return stock;
    }

    public int reorderLevel() {
        return reorderLevel;
    }

    private static Money requirePositive(Money price, String productName) {
        if (price == null || !price.isPositive()) {
            throw new ValidationException("El precio de «" + productName + "» debe ser mayor que cero.");
        }
        return price;
    }

    private static void requirePositive(int quantity) {
        if (quantity <= 0) {
            throw new ValidationException("La cantidad debe ser mayor que cero.");
        }
    }
}
