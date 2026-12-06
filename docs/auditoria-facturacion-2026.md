# Auditoría de facturación SERVIPRADA

Fecha de referencia: 2 de diciembre de 2026. Alcance: código existente, pruebas aisladas y fuentes oficiales consultadas. **Resultado: no está listo para emitir factura electrónica válida ante la DIAN.** El PDF generado es un documento interno, no una factura electrónica validada ni un documento de contingencia autorizado.

## Diagnóstico principal

Se reprodujo un fallo concreto al exportar el PDF: `NoSuchMethodError: com.lowagie.text.pdf.BaseFont.setIncludeCidSet(boolean)`. El proyecto forzaba OpenPDF 1.3.30, pero `jasperreports-pdf` 7.0.8 requiere `1.3.43.jaspersoft.2`. La compilación de los JRXML pasaba; el fallo ocurría durante la exportación. Se eliminó la dependencia directa incompatible y la prueba de generación y lectura del PDF pasó. **No se obtuvo el log de la operación concreta del usuario**, por lo que no se afirma que todas sus incidencias tengan esta única causa.

El proyecto realmente declara Java 17 y Spring Boot 3.5.16. Se mantuvo Java 17; las pruebas se ejecutaron con JDK 17.0.18. El JDK 25 encontrado no era compatible con la versión de Lombok configurada, y el wrapper de Maven falla en Windows por una ruta con espacios. Se utilizó Maven 3.9.9 instalado en la caché. El editor muestra además un aviso de fin del soporte abierto de Spring Boot 3.5; no se modificó esa versión en esta auditoría.

## Hallazgos y acciones

| Hallazgo | Prioridad | Causa | Acción y archivos | Verificación | Estado |
| --- | --- | --- | --- | --- | --- |
| No se generaba PDF | Crítico | OpenPDF forzado incompatible con JasperReports 7 | Se eliminó la versión directa en `pom.xml` | PDF mixto leído con OpenPDF; prueba de varias páginas | Corregido en prueba aislada |
| Documento aparentaba ser electrónico validado | Crítico | JRXML y correo afirmaban cumplimiento; se calculaba CUFE y QR sin contrato/validación demostrados | `FacturacionElectronicaService`, `factura_electronica.jrxml`, `factura.jrxml`, `FacturaEmailService`, controladores y `FacturasModule` | Texto PDF extraído y correo unitario; nuevos documentos sin CUFE/QR | Corregido para documentos nuevos; históricos requieren revisión |
| Respuesta HTTP considerada aprobación DIAN | Crítico | Se buscaba la cadena `aprobad` o un texto similar sin comprobar un documento de validación | `DianTransmisionService` conserva `ENVIADA`/`SIN_VALIDAR` para HTTP 2xx; error HTTP no se declara rechazo DIAN | `DianTransmisionServiceTest` | Falsa aprobación evitada; contrato real pendiente |
| Consecutivos internos y oficiales compartidos | Alto | La emisión local usaba el contador configurado como DIAN | `FacturacionConfigService`, `FacturacionElectronicaService`, `application.properties`: contador interno y prefijo `FACTURACION_PREFIJO_INTERNO`, por defecto `INT` | PostgreSQL: dos reservas concurrentes, rollback y contador oficial intacto | Corregido para nuevas emisiones internas; no migra históricos |
| Orden facturada parcialmente | Alto | Se ignoraban ventas activas abiertas | `FacturacionElectronicaService` bloquea su emisión antes de reservar número | Unitario y flujo PostgreSQL | Corregido |
| Facturas de clientes diferentes o ventas ya vinculadas | Alto | La consolidación no comprobaba el cliente ni alertaba de ventas previamente facturadas | `FacturacionElectronicaService` valida cliente y origen previo | Unitario de cliente distinto | Corregido; revisar datos históricos |
| Emisiones concurrentes del mismo origen | Alto | Comprobación de origen previo sin bloqueo del documento comercial | Bloqueos JPA existentes de orden/venta antes de buscar la factura | PostgreSQL: dos transacciones sobre una venta devuelven el mismo id y un vínculo | Corregido para el caso probado; concurrencia de orden pendiente |
| Aislamiento de documentos | Alto | El módulo general verificaba permisos pero no propiedad de las facturas | `FacturaRepository`, `FacturaAccesoService`, `FacturacionController`; `FacturaController` exige rol y permiso `sales.invoice.pdf` | MockMvc: propietario permitido, otro técnico y cliente denegados; listado filtrado | Corregido para casos probados |
| Venta directa sin acción visible | Alto | El endpoint de PDF no estaba conectado al módulo de ventas | `SalesModule`, `ActionMenu`: opción Documento interno para ventas directas pagadas/facturadas | Vitest de descarga con API simulada; HTTP backend con MockMvc | Implementado; recorrido con JWT real pendiente |
| Descuentos ignorados | Alto | El documento fija descuentos en cero; el significado del subtotal con descuentos no está definido | `FacturacionElectronicaService` rechaza descuentos globales o de línea antes de numerar | Unitarios de descuento global y por línea | Mitigado, no implementado el cálculo |
| Datos de factura mutables | Crítico | `cargarContexto` reconstruye líneas desde productos, servicios, órdenes y ventas actuales; no persiste instantánea por línea | Sin cambio de esquema: necesita diseño de instantánea y migración compatible | Inspección estática | Abierto, no usar como documento fiscal |
| Tratamiento tributario insuficiente | Crítico | Producto tiene porcentaje `impuesto`, servicio usa una tasa global; no hay clasificación gravado/exento/excluido, detalle por tarifa ni política verificable de precios incluidos | No se inventaron tarifas ni clasificaciones | Inspección; pruebas usan explícitamente tasa 0 solo como dato de prueba | Abierto; requiere configuración y validación contable |
| XML y transmisión no conformes | Crítico | UBL aplica 19 % genérico en el resumen y otros valores fijos; firma es XMLDSig, no XAdES-EPES; envío REST genérico sin contrato verificado | Se impide generar XML nuevo sin CUFE; no se marca aprobado a partir de texto HTTP | Inspección y tests de clasificación HTTP | Abierto; no enviar XML histórico ni activar producción |
| Configuración DIAN y numeración histórica | Alto | Resolución, fecha, rangos y responsabilidad tienen valores por defecto; no se ha verificado vigencia ni correspondencia con autorización real | Se evita presentarlos en el PDF interno | Revisión de configuración | Abierto: confirmar datos con DIAN y revisar registros históricos |
| Flujo de emisión por GET y configuraciones de desarrollo | Alto | El PDF puede causar persistencia y el perfil local deshabilita Flyway por defecto; no hay migración base V1 | No se modificaron reglas de operación ni se ejecutaron migraciones en la base real | Inspección | Abierto; revisar despliegue y versión de esquema |
| Sin implementación de notas crédito/débito | Alto | No se encontró flujo de notas ni conservación verificable de respuesta DIAN | Sin simulación de notas | Inspección | Abierto |
| Pago seleccionado tarde o no confirmado | Alto | Ventas directas se creaban pagadas y una orden podía entregarse sin cobro propio del servicio | `VentasService`, `OrdenDeServicioService`, controladores, UI de ventas/órdenes y migración V13 | Nequi permanece pendiente; solo `APPROVED` confirma la venta/orden; entrega bloqueada sin `pago_confirmado` | Implementado; contrato real Nequi pendiente |

## Controles de pago operativo

La venta directa y la entrega de una orden exigen elegir `EFECTIVO`, `TARJETA`, `TRANSFERENCIA` o `NEQUI`. En Nequi el backend registra una transacción con importe calculado en servidor, consulta el estado autenticado con el proveedor y no continúa mientras el resultado sea `CREATING`, `PENDING`, `UNCERTAIN`, rechazado, expirado o cancelado. El endpoint local rechaza explícitamente intentar confirmar Nequi sin pasar por la verificación del proveedor.

Para órdenes se persisten `forma_pago`, `pago_confirmado` y `fecha_pago_confirmado`. El cobro pendiente suma los servicios activos más las ventas abiertas de la orden, por lo que una orden sin productos también queda protegida. Al aprobarse un cobro Nequi, el sistema liquida las ventas abiertas y confirma la orden de forma atómica; la entrega y la emisión interna exigen ese estado confirmado. La migración `V13__pago_operativo_orden_servicio.sql` permite vincular una transacción a una venta o a una orden, con índices parciales para impedir cobros activos simultáneos.

`ContractPendingNequiGateway` sigue representando una integración no habilitada hasta disponer e implementar el contrato real de Nequi. Por tanto, esta preparación evita falsos positivos, pero no sustituye credenciales, firma/verificación contractual ni una transmisión real al proveedor. No debe habilitarse producción hasta validar esos aspectos y las URL/notificaciones permitidas.

## Relaciones y estados

- `OrdenDeServicio` contiene `OrdenDeServicioDetalle` con referencias a `Servicio`. Los productos se registran en `VentaDetalle`, vinculados a `Venta.ordenDeServicioId`; no se convirtió ningún servicio en inventario.
- `Factura` contiene totales y estado DIAN; `FacturaDetalleOrigen` vincula la factura a la orden y a cada venta. Los índices parciales de V8 evitan reutilizar el mismo origen cuando dicha migración está aplicada.
- Ventas de orden siguen la regla existente `ABIERTA` → `PAGADA` → `FACTURADA`. Una venta directa se registra `PAGADA` según la lógica existente y pasa a `FACTURADA` al generar su documento; este cambio no significa validación DIAN. En órdenes, la entrega también marca ventas pagadas como `FACTURADA`.
- La numeración interna nueva usa un registro `facturacion.interna.consecutivo.<PREFIJO>` en `configuracion_global`. No consume `facturacion.consecutivo`. El prefijo se configura mediante `FACTURACION_PREFIJO_INTERNO`; si coincide con el configurado como oficial se rechaza la emisión. La pantalla existente administra la configuración previa, no este nuevo prefijo interno.
- No se creó migración ni tabla nueva. No se modificaron registros históricos ni la configuración de una base real. La nomenclatura y campos históricos como `consecutivo_dian` no demuestran autorización fiscal.

## Pruebas y evidencia

Se ejecutaron 41 pruebas backend relacionadas, todas aprobadas: 12 de autorización, 9 de ventas, 5 de configuración, 3 de concurrencia, 5 de servicio de facturación, 2 de transmisión, 1 de correo, 3 de Jasper y 1 flujo de integración. Además, 7 pruebas frontend pasaron y `npm run build` finalizó correctamente. El build emitió advertencias de Tailwind con la versión de Node disponible.

La prueba de integración, con autenticaciones simuladas por Spring Security, verificó:

1. Venta pagada y orden con un servicio y un producto en un solo documento, con relación a ambos orígenes, total y texto del PDF.
2. Venta directa pagada y orden con solo servicio, con documentos independientes y totales de prueba.
3. PDF descargado por HTTP para el técnico propietario; 403 para otro técnico, un cliente con permiso mal asignado y una cuenta sin permiso.
4. Listado y PDF del módulo general limitados a los orígenes propios del técnico.
5. Dos reservas concurrentes distintas, rollback sin consumo, y dos emisiones de la misma venta con el mismo identificador y un solo vínculo.

La base fue un clúster **PostgreSQL 18** temporal en `127.0.0.1:55439`, `serviprada_facturacion_test`, con Flyway desactivado y esquema de prueba generado por Hibernate. La aplicación inicializó datos de ejemplo exclusivamente allí; la prueba concurrente creó ventas `TC-*` y documentos internos de prueba en ese clúster. El clúster se detuvo y sus archivos permanecen en la carpeta temporal `serviprada-facturacion-auditoria-20261202`. No se conectó a la base existente ni se eliminaron sus datos. El entorno no demuestra compatibilidad con PostgreSQL 16 ni con las migraciones existentes de producción.

La prueba de un PDF sin logo y de varias páginas usó datos de prueba en memoria. No se verificaron todas las combinaciones de logo, fuentes o plantillas personalizadas almacenadas en la base. No se ejecutó una compra/operación con JWT real en navegador, un envío real de correo ni una transmisión real a DIAN; tampoco se ejecutó la suite completa de todos los módulos.

Para aplicar los cambios al servicio que ya estaba en ejecución se necesita recompilarlo y reiniciarlo con Java 17. No se detuvo ni reinició el proceso existente durante la auditoría.

## Normativa y decisiones pendientes

La DIAN publica el [Anexo Técnico de Factura Electrónica de Venta 1.9](https://micrositios.dian.gov.co/sistema-de-facturacion-electronica/documentacion-tecnica/). La [Resolución DIAN 165 de 2023](https://normograma.dian.gov.co/dian/compilacion/docs/resolucion_dian_0165_2023.htm), cuyos artículos aparecen referenciados como compilados en la Resolución 000227 de 2025, reproduce y desarrolla los artículos 615, 616-1 y 617 del Estatuto Tributario y el Decreto 1625 de 2016. La consulta directa del texto completo de la Resolución 000227 y del Decreto 1625 no pudo extraerse mediante la herramienta; no se afirma haber verificado exhaustivamente todas sus modificaciones.

Como regla general, la factura electrónica requiere generación conforme al anexo, firma y transmisión para validación; su expedición comprende validación y entrega al adquirente, con excepciones específicas por contingencia DIAN. El PDF interno actual no cumple por sí solo esa función. Las notas crédito/débito y las contingencias tienen requisitos y trazabilidad propios; un PDF local no sustituye esos mecanismos. La [DIAN describe los requisitos de habilitación, firma y software](https://micrositios.dian.gov.co/sistema-de-facturacion-electronica/que-requieres-para-factura-electronicamente/).

Antes de habilitar una emisión fiscal real se necesita:

1. Confirmar con responsable contable la obligación de facturar y el tratamiento tributario individual de cada producto y servicio; definir descuentos, tarifas y si el precio incluye IVA.
2. Persistir instantáneas inmutables de líneas, impuestos, descuentos, emisor y adquirente; migrar mediante Flyway con estrategia para históricos y pruebas de compatibilidad.
3. Obtener autorización real de prefijo/rango/vigencia y clave técnica, separar definitivamente las series de producción y prueba y auditar los documentos históricos.
4. Implementar o contratar software habilitado, autenticación, anexo vigente, firma exigida, validación verificable, CUFE/QR correctos, entrega y conservación de XML y respuesta DIAN.
5. Implementar notas crédito/débito, conciliación y estados verificables sin sobrescribir documentos expedidos.
6. Probar Flyway, concurrencia de órdenes, seguridad con JWT, permisos de anulación y configuración, integridad de históricos, importes y descargas en PostgreSQL 16 y navegador con base aislada.

La información comercial y normativa debe ser revisada por un profesional colombiano competente. No se han certificado obligaciones tributarias concretas de SERVIPRADA.