# FacturaciÃ³n electrÃ³nica unificada (OS + Ventas)

MigraciÃ³n: `V8__facturacion_electronica_unificada.sql`. Plantilla: `src/main/resources/reports/factura_electronica.jrxml`.
Las tablas `orden_de_servicio` y `venta` no se modifican. El vÃ­nculo ya existe en `venta.orden_de_servicio_id`.

## 1. Determinar el tipo de origen (backend)

Al facturar una OS (`:osId`):

```sql
SELECT v.id FROM venta v
WHERE v.orden_de_servicio_id = :osId
  AND v.estado <> 'ANULADA'
  AND NOT EXISTS (SELECT 1 FROM factura_detalles_origen f WHERE f.venta_id = v.id);
```
- Sin filas: `ORDEN_SERVICIO_PURO`. Con filas: `ORDEN_SERVICIO_CON_VENTA`.
- Al facturar una venta suelta (`venta.orden_de_servicio_id IS NULL`): `VENTA_DIRECTA`.
- Si se intenta facturar una venta que pertenece a una OS, se debe redirigir a facturar la OS, para no emitir dos FE.
- Las ventas de una OS con estado `ABIERTA` deben cerrarse antes de facturar.

## 2. Datasource unificado (una sola consulta, UNION ALL)

ParÃ¡metros: `:osId` (nulo si VENTA_DIRECTA) y `:ventaId` (solo VENTA_DIRECTA). El IVA de los servicios no existe en
`servicio`; se recibe como `:ivaServicio` (p. ej. 19 o 0 segÃºn la responsabilidad del emisor).

```sql
-- A) Mano de obra / servicios de la OS
SELECT 1                                   AS orden_bloque,
       d.cantidad::numeric                 AS cantidad,
       s.codigo                            AS codigo,
       s.nombre                            AS descripcion,
       'Servicio'                          AS tipo,
       d.precio_unitario                   AS "valorUnitario",
       :ivaServicio::numeric               AS "ivaPorcentaje",
       d.cantidad * d.precio_unitario      AS total
FROM orden_de_servicio_detalle d
JOIN servicio s ON s.id = d.servicio_id
WHERE d.orden_de_servicio_id = (SELECT id FROM orden_de_servicio WHERE id = :osId)
  AND d.activo = true

UNION ALL

-- B) Repuestos/productos de TODAS las ventas asociadas a la OS (o la venta directa)
SELECT 2,
       vd.cantidad::numeric,
       p.id,
       p.name,
       'Bien',
       vd.precio_unitario,
       p.impuesto,                         -- % de IVA del producto (numeric(5,2))
       vd.subtotal
FROM venta v
JOIN venta_detalle vd ON vd.venta_id = v.id
JOIN product p        ON p.id = vd.product_id
WHERE v.estado <> 'ANULADA'
  AND ( (:osId IS NOT NULL AND v.orden_de_servicio_id = :osId)
     OR (:ventaId IS NOT NULL AND v.id = :ventaId) )
  AND NOT EXISTS (SELECT 1 FROM factura_detalles_origen f WHERE f.venta_id = v.id)
ORDER BY orden_bloque, descripcion;
```

Notas de mapeo:
- `orden_de_servicio_detalle.orden_de_servicio_id` y `orden_de_servicio_detalle.servicio_id` aparecen en el JPA; hay que verificar los nombres reales de columna.
- `venta_detalle.impuesto` es `numeric(10,2)` y puede ser un monto, no un porcentaje. Por eso se usa `product.impuesto` como %. Si prefieres el monto guardado, calcula `ivaPorcentaje = impuesto / NULLIF(subtotal - impuesto, 0) * 100`.
- `p.name` y `p.id` pueden requerir comillas o el nombre real de tabla (`product`).
- Si los productos estÃ¡n en `venta_detalle.tipo_item = 'SERVICIO'` sin `product_id`, cambia el `JOIN product` por `LEFT JOIN` y usa `COALESCE`.

## 3. Cabecera (parÃ¡metros) y totales

```sql
-- Datos de la OS y del equipo
SELECT o.id AS "ORIGEN_ID", o.diagnostico AS "DIAGNOSTICO", o.solucion AS "SOLUCION",
       m.nombre AS "EQUIPO_MARCA", ce.electrodomestico_modelo AS "EQUIPO_MODELO", ce.numero_serie AS "EQUIPO_SERIE",
       o.observaciones AS "OBSERVACIONES", o.garantia_servicio
FROM orden_de_servicio o
JOIN cliente_electrodomesticos ce ON ce.id = o.cliente_electrodomestico_id
LEFT JOIN marca_electrodomestico m ON m.id = ce.marca_electrodomestico_id
WHERE o.id = :osId;

-- Lista de ventas para $P{VENTAS_ASOCIADAS}
SELECT string_agg(v.id, ', ' ORDER BY v.fecha) FROM venta v
WHERE v.orden_de_servicio_id = :osId AND v.estado <> 'ANULADA';
```

`SUBTOTAL`, `BASE_IVA_0`, `BASE_IVA_19`, `IVA_19` y `TOTAL_PAGAR` se calculan en Java sobre las mismas filas del datasource,
para que la tabla y los totales cuadren (`descuento` de las ventas va a `DESCUENTOS`).

Registro fiscal (misma transacciÃ³n):
1. `numero = nextval('factura_consecutivo_seq')` y `consecutivo_dian = 'FE-' || lpad(numero::text, 6, '0')`.
2. `INSERT INTO facturas (...)`.
3. `INSERT INTO factura_detalles_origen` (una fila con la OS y una por cada venta).

Los Ã­ndices Ãºnicos parciales impiden facturar dos veces el mismo documento.

## 4. ConfiguraciÃ³n en JasperSoft Studio

| ParÃ¡metro | Clase | Valores / uso |
|---|---|---|
| `TIPO_ORIGEN` | String | `ORDEN_SERVICIO_CON_VENTA`, `ORDEN_SERVICIO_PURO`, `VENTA_DIRECTA` |
| `ORIGEN_ID` | String | CÃ³digo de la OS (SP-O-000037) o de la venta si es `VENTA_DIRECTA` |
| `VENTAS_ASOCIADAS` | String | Ventas de la OS separadas por coma; vacÃ­o si no hay |
| `EQUIPO_MARCA`, `EQUIPO_MODELO`, `EQUIPO_SERIE`, `DIAGNOSTICO`, `SOLUCION` | String | Solo se usan si el origen es una OS |
| `FE_CONSECUTIVO`, `CUFE`, `QR_IMAGE`, `RES_*`, `EMPRESA_*`, `CLIENTE_*`, totales | | Igual que antes |

Expresiones (Properties â†’ Print When Expression):

- **Banda "Datos del equipo"** (header del grupo `CUERPO`):
  `!"VENTA_DIRECTA".equals($P{TIPO_ORIGEN})`. Se oculta la secciÃ³n completa en venta directa.
  (Equivale a la que pediste, `$P{TIPO_ORIGEN}.equals("VENTA_DIRECTA")`, invertida para mostrar. Usa la forma literal-primero para evitar un NullPointerException.)
- **Etiqueta de referencia (campo de texto):**
  - `VENTA_DIRECTA`: "Venta Asoc.: VT-000102".
  - OS pura: "Orden de Servicio Asoc.: SP-O-000037".
  - OS con venta: "Orden de Servicio Asoc.: SP-O-000037 | Venta Asoc.: V-BQ-000102, â€¦".
- **Detalle:** una sola banda `detail` con los fields `cantidad`, `codigo`, `descripcion`, `tipo`, `valorUnitario`, `ivaPorcentaje` y `total`.
  El `ORDER BY orden_bloque` deja primero los servicios y luego los repuestos, sin necesidad de condicionales.
- En el `JRBeanCollectionDataSource`/`ResultSet`, los alias deben coincidir exactamente (por eso los alias entre comillas dobles en SQL).
- Si el emisor es No Responsable de IVA, pasa `:ivaServicio = 0` y `EMPRESA_RESPONSABILIDAD` en consecuencia.

