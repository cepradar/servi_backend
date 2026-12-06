# Matriz funcional: funcionalidad → permiso → datos auxiliares → endpoint contextual propuesto

Documento generado para auditar controladores y proponer endpoints de contexto funcional (sin crear permisos nuevos).

Formato por entrada:
- Controller: ruta al controlador
- Permisos existentes: permiso(s) usado(s) en `@PreAuthorize`
- Datos auxiliares necesarios: catálogos o entidades de referencia
- Endpoint contextual propuesto: ruta + payload breve + permiso protector

---

## ClienteController
- Controller: src/main/java/com/inventory/controller/ClienteController.java
- Permisos existentes: `clients.create`, `clients.read`, `clients.update`, `clients.delete`
- Datos auxiliares necesarios: `DocumentoTipo` (tipos de documento)
- Endpoint contextual propuesto: `/api/clientes/form-data` → { documentoTipos: [...] } protegido con `clients.read`

## ClienteElectrodomesticoController
- Controller: src/main/java/com/inventory/controller/ClienteElectrodomesticoController.java
- Permisos existentes: `clients.*`, `electrodomesticos.*`, `orders.read`
- Datos auxiliares necesarios: `Marcas`, `Categorias de electrodomésticos`, `Estados`
- Endpoint contextual propuesto: `/api/clientes/electrodomesticos/form-data` → { marcas:[], categorias:[], estados:[] } protegido con `clients.read` o `electrodomesticos.read`

## DocumentoTipoController
- Controller: src/main/java/com/inventory/controller/DocumentoTipoController.java
- Permisos existentes: `config.document-types.*` (admin)
- Datos auxiliares necesarios: (es el catálogo de tipos de documento)
- Endpoint contextual propuesto: `/api/documento-tipos` (ya existe) → usar `config.document-types.read`

## ProveedorController
- Controller: src/main/java/com/inventory/controller/ProveedorController.java
- Permisos existentes: `config.proveedores.*`, `suppliers.*`
- Datos auxiliares necesarios: `Condiciones de pago`, `Categorías proveedor`
- Endpoint contextual propuesto: `/api/proveedores/form-data` → { condicionesPago:[], categorias:[] } protegido con `config.proveedores.read`

## MarcaElectrodomesticoController
- Controller: src/main/java/com/inventory/controller/MarcaElectrodomesticoController.java
- Permisos existentes: `config.appliance-cat.*`, `marcas.*`
- Datos auxiliares necesarios: `Categorias electrodoméstico`
- Endpoint contextual propuesto: `/api/marcas/form-data` → { categorias:[] } protegido con `config.appliance-cat.read`

## CategoriaElectrodomesticoController
- Controller: src/main/java/com/inventory/controller/CategoriaElectrodomesticoController.java
- Permisos existentes: `config.product-cat.*`
- Datos auxiliares necesarios: (catálogo de categorías)
- Endpoint contextual propuesto: `/api/config/categorias-electrodomesticos` (ya existe) protegido con `config.product-cat.read`

## CategoryController
- Controller: src/main/java/com/inventory/controller/CategoryController.java
- Permisos existentes: `config.product-cat.*`
- Datos auxiliares necesarios: (categorías generales)
- Endpoint contextual propuesto: `/api/config/categories/form-data` → { categorias:[] } protegido con `config.product-cat.read`

## ProductController
- Controller: src/main/java/com/inventory/controller/ProductController.java
- Permisos existentes: `inventory.*`, `products.*`
- Datos auxiliares necesarios: `Marcas`, `Categorias`, `Proveedores`, `Unidades`
- Endpoint contextual propuesto: `/api/productos/form-data` → { marcas:[], categorias:[], proveedores:[], unidades:[] } protegido con `products.read`

## OrdenDeServicioController
- Controller: src/main/java/com/inventory/controller/OrdenDeServicioController.java
- Permisos existentes: `orders.*`
- Datos auxiliares necesarios: `Clientes`, `Servicios`, `Técnicos`, `Sedes`, `Estados de orden`
- Endpoint contextual propuesto: `/api/ordenes/form-data` → { clientes:[], servicios:[], tecnicos:[], sedes:[], estados:[] } protegido con `orders.read`

## ServicioController
- Controller: src/main/java/com/inventory/controller/ServicioController.java
- Permisos existentes: `services.*`
- Datos auxiliares necesarios: `Categorias de servicio`, `Unidades`
- Endpoint contextual propuesto: `/api/servicios/form-data` → { categorias:[], unidades:[] } protegido con `services.read`

## VentasController
- Controller: src/main/java/com/inventory/controller/VentasController.java
- Permisos existentes: `sales.*`
- Datos auxiliares necesarios: `Clientes`, `Productos`, `Impuestos`, `Formas de pago`
- Endpoint contextual propuesto: `/api/ventas/form-data` → { clientes:[], productos:[], impuestos:[], formasPago:[] } protegido con `sales.read`
- Las consultas de ventas por producto, fecha y comprador y el total por fecha limitan al técnico a sus propias ventas. ADMIN conserva la consulta global.
- El pago manual requiere `sales.create`: ADMIN puede pagar ventas normales; TECNICO solo ventas de órdenes asignadas o ventas propias sin orden. Las compras online requieren confirmación del proveedor y no se pueden pagar mediante el endpoint manual.

## FacturaController
- Controller: src/main/java/com/inventory/controller/FacturaController.java
- Permisos existentes: `isAuthenticated()`
- Datos auxiliares necesarios: `ReportTemplates`, `DocumentoTipo`, `Configuración de facturación`
- Endpoint contextual propuesto: `/api/facturas/form-data` → { reportTemplates:[], documentoTipos:[], configFactura:{} } protegido con permiso existente (p.ej. `reports.read` o autenticación)

## ReportTemplateController
- Controller: src/main/java/com/inventory/controller/ReportTemplateController.java
- Permisos existentes: `reports.*`, `report_template_*`
- Datos auxiliares necesarios: `TipoDocumento`, `Módulos`
- Endpoint contextual propuesto: `/api/reports/form-data` → { documentoTipos:[], modulos:[] } protegido con `reports.read`

## PermisosController
- Controller: src/main/java/com/inventory/controller/PermisosController.java
- Permisos existentes: `config.roles.*`, `permissions.*`
- Datos auxiliares necesarios: `Roles`, `Permissions` (catálogo)
- Endpoint contextual propuesto: `/api/permits/context` → { roles:[], permissions:[] } protegido con `permissions.read`

## RolesController
- Controller: src/main/java/com/inventory/controller/RolesController.java
- Permisos existentes: `config.user-types.*`, `roles.*`
- Datos auxiliares necesarios: `Permissions`, `Sedes` (si aplica)
- Endpoint contextual propuesto: `/api/roles/form-data` → { permissions:[], sedes:[] } protegido con `roles.read`

## UserManagementController
- Controller: src/main/java/com/inventory/controller/UserManagementController.java
- Permisos existentes: `users.*`, `config.user-types.read`, `config.sedes.*`
- Datos auxiliares necesarios: `Roles`, `Sedes`, `Tipos de usuario`
- Endpoint contextual propuesto: `/api/usuarios/form-data` → { roles:[], sedes:[], tiposUsuario:[] } protegido con `users.read`

## CompanyController
- Controller: src/main/java/com/inventory/controller/CompanyController.java
- Permisos existentes: `company.*`
- Datos auxiliares necesarios: `Sedes`, `Configuración empresa`
- Endpoint contextual propuesto: `/api/company/form-data` → { sedes:[], config: {} } protegido con `company.read` (nota: exponer parte anónima para landing ya aplicado)

## SedeController
- Controller: src/main/java/com/inventory/controller/SedeController.java
- Permisos existentes: `config.company.read`, `config.company.write`
- Datos auxiliares necesarios: (catálogo `Sede`)
- Endpoint contextual propuesto: `/api/sedes` (ya existe) protegido con `config.company.read`

## ConfiguracionGlobalController
- Controller: src/main/java/com/inventory/controller/ConfiguracionGlobalController.java
- Permisos existentes: `config.global.*`
- Datos auxiliares necesarios: `Parámetros globales`
- Endpoint contextual propuesto: `/api/config/global/form-data` → { parametros:[] } protegido con `config.global.read`

## EventoProductoController
- Controller: src/main/java/com/inventory/controller/EventoProductoController.java
- Permisos existentes: `eventos.read`, `audit.read`
- Datos auxiliares necesarios: `Clientes`, `Productos`, `Estados evento`
- Endpoint contextual propuesto: `/api/eventos/form-data` → { clientes:[], productos:[], estados:[] } protegido con `eventos.read`

## AuditoriaController
- Controller: src/main/java/com/inventory/controller/AuditoriaController.java
- Permisos existentes: `audit.read`, `auditoria.read`
- Datos auxiliares necesarios: `Usuarios`, `Sedes`, `Acciones`
- Endpoint contextual propuesto: `/api/auditoria/form-data` → { usuarios:[], sedes:[], acciones:[] } protegido con `audit.read`

---

Notas:
- No se proponen permisos nuevos; los endpoints contextuales deben protegerse con los permisos funcionales ya existentes.
- Implementación recomendada: endpoints GET que devuelvan solo los catálogos mínimos necesarios para poblar formularios (IDs y nombres), paginados o filtrables cuando corresponda.
- Siguiente paso tras aprobación: implementar select endpoints reutilizando servicios existentes y añadiendo tests de autorización.

## Ejemplos de respuesta JSON (endpoints `/form-data` implementados)

1) `GET /api/clientes/form-data` — permiso: `clients.read`

Ejemplo respuesta:

{
	"documentoTipos": [
		{ "id": "CC", "name": "Cédula de ciudadanía", "activo": true },
		{ "id": "NIT", "name": "NIT", "activo": true }
	]
}

2) `GET /api/products/form-data` — permiso: `inventory.read` o `products.read`

Ejemplo respuesta:

{
	"marcas": [ { "id": 1, "nombre": "Marca A", "activo": true } ],
	"categorias": [ { "id": "CAT1", "name": "Categoría 1" } ],
	"proveedores": [ { "id": 10, "nombre": "Proveedor X", "nit": "900123" } ],
	"unidades": [ "UNIDAD", "KG", "LT", "METRO" ]
}

3) `GET /api/users/form-data` — permiso: `users.read` o `config.user-types.read`

Ejemplo respuesta:

{
	"roles": [ { "id": 1, "name": "ADMIN" }, { "id": 2, "name": "TECNICO" } ],
	"sedes": [ { "codigoSede": "BOG01", "nombre": "Bogotá Centro" } ]
}

4) `GET /api/ventas/form-data` — permiso: `sales.read`

Ejemplo respuesta:

{
	"clientes": [ { "nit": "800111", "nombre": "ACME S.A." } ],
	"productos": [ { "id": "P-001", "name": "Producto 1", "price": 12000 } ],
	"sedes": [ { "codigoSede": "BOG01", "nombre": "Bogotá Centro" } ],
	"formasPago": [ "EFECTIVO", "TARJETA", "TRANSFERENCIA" ]
}

5) `GET /api/ordenes/form-data` — permiso: `orders.read`

Ejemplo respuesta:

{
	"clientes": [ { "nit": "800111", "nombre": "ACME S.A.", "tipoDocumentoId": "NIT" } ],
	"servicios": [ { "codigo": "SVC01", "nombre": "Diagnóstico" } ],
	"tecnicos": [ { "username": "juan", "firstName": "Juan", "lastName": "Pérez" } ],
	"sedes": [ { "codigoSede": "BOG01", "nombre": "Bogotá Centro" } ],
	"estados": [ { "id": "RECIBIDO", "nombre": "Recibido" }, { "id": "ENTREGADO", "nombre": "Entregado" } ]
}

---

Si deseas, genero tests de integración (`@SpringBootTest` + `MockMvc`) que verifiquen estos endpoints con roles/authorities simuladas y respuestas esperadas.
