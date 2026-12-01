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
