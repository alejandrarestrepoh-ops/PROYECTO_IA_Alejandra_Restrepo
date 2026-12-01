# Tienda Backend - Prototipo

## Cómo arrancar

```bash
cd tienda_backend
python -m venv venv
source venv/bin/activate   # Windows: venv\Scripts\activate
pip install -r requirements.txt
uvicorn app.main:app --reload
Abre [127.0.0.1/docs](http://127.0.0.1:8000/docs)

Cómo correr las pruebas
Bash
pytest tests/ -v
Texto

---

### Resumen de cómo se resolvieron los problemas de negocio

| Problema | Solución implementada |
|---------|-----------------------|
| No vender stock inexistente | Transacción + `SELECT FOR UPDATE` + optimistic locking |
| Descuentos por cantidad y membresía Premium | Motor de precios que suma reglas y aplica tope de seguridad |
| Promociones combinables en fechas especiales | Tabla de promociones con fechas y flag `is_combinable` |
| Pagos con tarjeta / PayPal / transferencia | Estrategia por método de pago + estado de la transferencia pendiente |

El sistema está listo para que lo pruebes inmediatamente. Si quieres, en el siguiente paso podemos añadir carga inicial de productos, autenticación o integración real con Stripe/PayPal.