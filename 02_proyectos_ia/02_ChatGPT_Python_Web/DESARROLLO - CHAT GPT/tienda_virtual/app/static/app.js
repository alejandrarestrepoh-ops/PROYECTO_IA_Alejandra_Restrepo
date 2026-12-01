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
