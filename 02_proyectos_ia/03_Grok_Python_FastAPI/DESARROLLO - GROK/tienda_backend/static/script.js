const API_URL = "";

// ========== UTILIDADES ==========
function showAlert(message, type = "info") {
    const container = document.getElementById("alert-container");
    const alert = document.createElement("div");
    alert.className = `alert alert-${type}`;
    alert.innerHTML = `<span>${message}</span>`;
    container.appendChild(alert);

    setTimeout(() => {
        alert.style.opacity = "0";
        alert.style.transform = "translateX(100%)";
        alert.style.transition = "all 0.3s";
        setTimeout(() => alert.remove(), 300);
    }, 4500);
}

function formatPrice(price) {
    return new Intl.NumberFormat("es-ES", {
        style: "currency",
        currency: "EUR"
    }).format(price);
}

// ========== PRODUCTOS ==========
async function loadProducts() {
    try {
        const res = await fetch(`${API_URL}/products/`);
        if (!res.ok) throw new Error("Error al cargar productos");
        const products = await res.json();
        renderProductsTable(products);
        return products;
    } catch (err) {
        showAlert("No se pudieron cargar los productos", "error");
        console.error(err);
        return [];
    }
}

function renderProductsTable(products) {
    const container = document.getElementById("products-table-container");

    if (products.length === 0) {
        container.innerHTML = `<div class="empty-state">No hay productos aún. ¡Crea el primero!</div>`;
        return;
    }

    let html = `
        <table>
            <thead>
                <tr>
                    <th>ID</th>
                    <th>Nombre</th>
                    <th>Precio</th>
                    <th>Stock</th>
                </tr>
            </thead>
            <tbody>
    `;

    products.forEach(p => {
        let stockClass = "stock-ok";
        if (p.stock === 0) stockClass = "stock-out";
        else if (p.stock < 5) stockClass = "stock-low";

        html += `
            <tr>
                <td>${p.id}</td>
                <td>${p.name}</td>
                <td>${formatPrice(p.price)}</td>
                <td class="${stockClass}">${p.stock}</td>
            </tr>
        `;
    });

    html += `</tbody></table>`;
    container.innerHTML = html;
}

// Crear producto
document.getElementById("form-product").addEventListener("submit", async (e) => {
    e.preventDefault();

    const name = document.getElementById("product-name").value.trim();
    const price = parseFloat(document.getElementById("product-price").value);
    const stock = parseInt(document.getElementById("product-stock").value);

    try {
        const res = await fetch(`${API_URL}/products/`, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ name, price, stock })
        });

        if (!res.ok) {
            const err = await res.json();
            throw new Error(err.detail || "Error al crear producto");
        }

        showAlert(`Producto "${name}" creado correctamente`, "success");
        e.target.reset();
        loadProducts();
        // Actualizar también los selects de la venta
        populateProductSelects();
    } catch (err) {
        showAlert(err.message, "error");
    }
});

// ========== CLIENTES ==========
async function loadCustomers() {
    try {
        const res = await fetch(`${API_URL}/customers/`);
        if (!res.ok) throw new Error("Error al cargar clientes");
        const customers = await res.json();

        const select = document.getElementById("customer-select");
        select.innerHTML = `<option value="">Selecciona un cliente</option>`;

        customers.forEach(c => {
            const badge = c.membership === "premium" ? " ★ Premium" : "";
            select.innerHTML += `<option value="${c.id}">${c.name}${badge}</option>`;
        });
    } catch (err) {
        showAlert("No se pudieron cargar los clientes", "error");
        console.error(err);
    }
}

// ========== VENTA ==========
let productOptions = [];

async function populateProductSelects() {
    productOptions = await loadProducts();
    // Actualizar todos los selects existentes
    document.querySelectorAll(".product-select").forEach(select => {
        const currentValue = select.value;
        select.innerHTML = `<option value="">Producto...</option>`;
        productOptions.forEach(p => {
            select.innerHTML += `<option value="${p.id}" data-price="${p.price}" data-stock="${p.stock}">
                ${p.name} (${formatPrice(p.price)}) — Stock: ${p.stock}
            </option>`;
        });
        select.value = currentValue;
    });
}

function addOrderItem() {
    const container = document.getElementById("order-items");
    const div = document.createElement("div");
    div.className = "item-row";

    div.innerHTML = `
        <select class="product-select" required>
            <option value="">Producto...</option>
            ${productOptions.map(p => 
                `<option value="${p.id}" data-price="${p.price}" data-stock="${p.stock}">
                    ${p.name} (${formatPrice(p.price)}) — Stock: ${p.stock}
                </option>`
            ).join("")}
        </select>
        <input type="number" class="quantity-input" min="1" value="1" required placeholder="Cant." style="max-width: 90px;">
        <button type="button" class="btn-remove">✕</button>
    `;

    div.querySelector(".btn-remove").addEventListener("click", () => div.remove());
    container.appendChild(div);
}

document.getElementById("btn-add-item").addEventListener("click", addOrderItem);

// Mostrar/ocultar campo de referencia
document.getElementById("payment-method").addEventListener("change", (e) => {
    const refGroup = document.getElementById("ref-group");
    refGroup.style.display = (e.target.value === "paypal" || e.target.value === "bank_transfer") 
        ? "block" : "none";
});

// Enviar venta
document.getElementById("form-order").addEventListener("submit", async (e) => {
    e.preventDefault();

    const customerId = parseInt(document.getElementById("customer-select").value);
    const paymentMethod = document.getElementById("payment-method").value;
    const externalRef = document.getElementById("external-ref").value.trim() || null;

    const itemRows = document.querySelectorAll("#order-items .item-row");
    if (itemRows.length === 0) {
        showAlert("Añade al menos un producto a la venta", "error");
        return;
    }

    const items = [];
    for (const row of itemRows) {
        const productId = parseInt(row.querySelector(".product-select").value);
        const quantity = parseInt(row.querySelector(".quantity-input").value);
        if (!productId || quantity < 1) {
            showAlert("Revisa los productos y cantidades", "error");
            return;
        }
        items.push({ product_id: productId, quantity });
    }

    const payload = {
        customer_id: customerId,
        items: items,
        payment_method: paymentMethod,
        external_reference: externalRef
    };

    try {
        const res = await fetch(`${API_URL}/orders/`, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify(payload)
        });

        const data = await res.json();

        if (!res.ok) {
            // Manejo específico de falta de stock
            const detail = data.detail || "Error al procesar la venta";
            showAlert(detail, "error");
            return;
        }

        // Éxito
        showAlert(
            `✅ Venta #${data.id} confirmada. Total: ${formatPrice(data.total)}`,
            "success"
        );

        // Limpiar formulario de venta
        document.getElementById("order-items").innerHTML = "";
        addOrderItem(); // dejar una fila vacía
        document.getElementById("form-order").reset();
        document.getElementById("ref-group").style.display = "none";

        // Actualizar inventario
        loadProducts();
        populateProductSelects();

    } catch (err) {
        showAlert("Error de conexión con el servidor", "error");
        console.error(err);
    }
});

// ========== INICIALIZACIÓN ==========
document.addEventListener("DOMContentLoaded", async () => {
    await loadCustomers();
    await populateProductSelects();
    addOrderItem(); // primera fila de producto
});