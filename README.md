# inventory-backend

API REST construida con **Spring Boot 3.4 · Java 17 · PostgreSQL**.

Provee autenticación JWT, control de acceso basado en roles (RBAC), gestión de inventario, ventas, órdenes de servicio, clientes, reportes JasperReports y auditoría.

---

## Tabla de Contenidos

1. [Requisitos](#requisitos)
2. [Configuración rápida](#configuración-rápida)
3. [Variables de entorno](#variables-de-entorno)
4. [Ejecución en desarrollo](#ejecución-en-desarrollo)
5. [Generación del ejecutable JAR](#generación-del-ejecutable-jar)
6. [Instalación directa en servidor](#instalación-directa-en-servidor)
7. [API Endpoints principales](#api-endpoints-principales)
8. [Swagger UI](#swagger-ui)
9. [Estructura del proyecto](#estructura-del-proyecto)
10. [Base de datos](#base-de-datos)
11. [Producción](#producción)

---

## Requisitos

| Herramienta | Versión mínima |
|---|---|
| Java (JDK) | 17 |
| Maven | 3.9+ (incluido el wrapper `mvnw`) |
| PostgreSQL | 14+ |

---

## Configuración rápida

```bash
# 1. Clonar el repositorio
git clone https://github.com/TU_USUARIO/inventory-backend.git
cd inventory-backend

# 2. Revisar la configuración de pruebas
# .env.test usa una base SERVI_TEST aislada

# 3. Arrancar en desarrollo
SPRING_PROFILES_ACTIVE=test ./mvnw spring-boot:run  # Linux/macOS
$env:SPRING_PROFILES_ACTIVE='test'; .\mvnw.cmd spring-boot:run  # Windows
```

---

## Variables de entorno

Usa `.env.test` para pruebas y `.env.production` para producción del backend. El frontend mantiene sus propios archivos `.env.test` y `.env.production` para `VITE_*`.

| Variable | Descripción | Valor por defecto |
|---|---|---|
| `DB_URL` | JDBC URL de PostgreSQL | `jdbc:postgresql://localhost:5432/SERVI_TEST` |
| `DB_USER` | Usuario PostgreSQL | `postgres` |
| `DB_PASSWORD` | Contraseña PostgreSQL | *(vacío)* |
| `JWT_SECRET` | Clave secreta JWT (mínimo 256 bits) | *(requerida)* |
| `JWT_EXPIRATION_MS` | Expiración del token en ms | `36000000` (10 h) |
| `EMAIL_ENCRYPTION_KEY` | Clave Base64 de 32 bytes para cifrar credenciales SMTP guardadas desde Configuración | *(requerida para guardar/cambiar la contraseña SMTP)* |
| `APP_CORS_ORIGINS` | Orígenes CORS permitidos (coma) | `http://localhost:5173` |
| `SERVER_PORT` | Puerto HTTP del servidor | `8080` |
| `REPORTS_STORAGE_PATH` | Ruta de almacenamiento de reportes | `./reports-storage` |
| `PRODUCT_IMAGES_STORAGE_PATH` | Directorio persistente para fotografías JPEG/PNG de productos | `./product-images` |
| `PRODUCT_IMAGES_MAX_FILE_SIZE` | Tamaño máximo por fotografía, en bytes | `5242880` (5 MiB) |
| `MULTIPART_MAX_FILE_SIZE` | Límite HTTP por archivo multipart (debe ser igual o mayor al límite de foto) | `10MB` |
| `MULTIPART_MAX_REQUEST_SIZE` | Límite HTTP total multipart, incluido overhead | `10MB` |
| `DDL_AUTO` | Estrategia Hibernate DDL | `update` |

> **Producción:** Establece `SPRING_PROFILES_ACTIVE=production`, `DDL_AUTO=validate` y gestiona el esquema con Flyway.

### Correo SMTP

Genera `EMAIL_ENCRYPTION_KEY` fuera del repositorio con `openssl rand -base64 32` y configúrala en el entorno del servicio antes de guardar o cambiar la contraseña SMTP desde Configuración. La clave debe permanecer estable entre reinicios y mantenerse en el gestor de secretos del entorno; no la incluyas en Git. Cambiarla sin volver a cifrar las credenciales guardadas impedirá descifrarlas.

Las migraciones Flyway V21–V23 agregan la configuración SMTP, las tareas programadas y la marca de notificación de garantía. Flyway queda habilitado en `test` y `production`; en producción revisa el historial de migraciones y respalda la base antes del despliegue.

---

## Ejecución en desarrollo

```bash
# Compilar sin tests
./mvnw compile -DskipTests

# Ejecutar con Maven
./mvnw spring-boot:run

# Ejecutar jar empaquetado
./mvnw package -DskipTests
java -jar target/inventory-backend-*.jar
```

El servidor arranca en `http://localhost:8080`.

---

## Catálogo público y fotografías de productos

Las rutas `GET /api/public/productos` y `GET /api/public/productos/{id}` exponen únicamente productos activos y campos comerciales. El listado permite `search`, `categoryId`, `sortBy` (`name` o `price`), `direction` (`asc` o `desc`), `page` y `size` (máximo 50). Las categorías disponibles se consultan en `GET /api/public/productos/categorias`. Una foto existente se lee en `GET /api/public/productos/{id}/imagen`; los productos sin foto devuelven `imageUrl: null` para usar el respaldo local del frontend. El listado también acepta `applianceTypeId`, y los tipos de electrodoméstico con productos activos se consultan en `GET /api/public/productos/tipos-electrodomestico`. `GET /api/public/servicios` lista los servicios activos (nombre, descripción, precio base, tiempo estimado, garantía, categoría y electrodoméstico) para el catálogo de servicios del landing, que abre WhatsApp con la solicitud prellenada.

La carga/reemplazo y eliminación usan `POST /api/products/{id}/image` (multipart `file`) y `DELETE /api/products/{id}/image`. La consulta administrativa está en `GET /api/products/{id}/image`. Se conservan las comprobaciones de rol ADMIN y de los permisos existentes `inventory.update`/`products.update` para escritura y `inventory.read`/`products.read` para lectura. Solo se aceptan JPEG y PNG; se valida y decodifica el contenido real, se vuelve a codificar la imagen y se genera un nombre de servidor aleatorio.

## Carrito y checkout

El catálogo y sus precios vigentes son de lectura pública. `POST /api/ventas/checkout` y `GET /api/ventas/mis-compras` requieren una sesión autenticada con el permiso `ecommerce.read`; cualquier rol puede usar el flujo si tiene ese permiso, sin abrir las operaciones administrativas de ventas. El documento de la cuenta autenticada debe coincidir con el documento del perfil en `clientes`. Para NIT con dígito verificador, se acepta tanto el NIT completo como el valor sin ese dígito, con o sin guion cuando el dígito está concatenado. Si no existe un perfil coincidente o el documento no identifica uno de forma única, se debe corregir el documento o el perfil antes de volver a intentar la compra. El historial devuelve solo compras Ecommerce del comprador autenticado; no acepta un ID de cliente o usuario desde el navegador.

El backend crea una venta `ABIERTA` con sede `ONLINE` y la atribuye al usuario autenticado que realiza la compra. No se requiere una cuenta técnica o reservada para registrar ventas Ecommerce. La migración V11 agrega `venta.checkout_key`, una clave idempotente única por intento.

Los precios y subtotales se toman de los productos en el servidor; el precio enviado por el navegador solo permite detectar cambios y exigir una nueva confirmación. El stock se valida al crear el checkout, pero solo se descuenta, con bloqueo transaccional y auditoría, cuando el personal confirma el pago mediante el flujo protegido existente. El checkout no marca la venta como pagada, no emite factura ni solicita dirección o pago en línea. El autorregistro público se realiza mediante `POST /auth/register-client`, que asigna exclusivamente el rol existente `CLIENTE`; `POST /auth/register` permanece reservado a ADMIN. El rol CLIENTE no recibe permisos administrativos. Contrasta la migración con el esquema de PostgreSQL del entorno antes del despliegue.

## Pagos con Nequi Push (sandbox)

**Estado: el adaptador HTTP de Nequi NO está implementado.** El contrato oficial (autenticación, creación del pago, `getstatus`, reverso y webhook) requiere login en el portal de Nequi y no se pudo consultar, por lo que no se inventó. Todo lo demás está listo: la interfaz `NequiGateway` (`com.inventory.payment.nequi`), la máquina de estados, la idempotencia, el webhook, la conciliación con la venta y la UI. Hoy `ContractPendingNequiGateway` responde con error explícito `NEQUI_CONTRACT_NOT_IMPLEMENTED` (HTTP 503) sin tocar la red. No hay pruebas contra el sandbox real ni certificación Nequi.

- Migración `V12__pago_transaccion.sql`: tabla `pago_transaccion` con índices únicos por referencia de comercio, clave de idempotencia y un índice parcial que impide más de un cobro activo o aprobado por venta.
- Endpoints: `POST /api/pagos/nequi/ventas/{ventaId}` (inicia; body `phoneNumber` `^3\d{9}$` e `idempotencyKey` UUID) y `GET /api/pagos/nequi/ventas/{ventaId}` (estado), ambos con `ecommerce.read` y solo para el dueño de la compra. `POST /api/pagos/nequi/webhook` es público: su contenido nunca prueba el pago, solo identifica la transacción, y el resultado siempre se confirma con la consulta de estado.
- Estados: CREATING, PENDING, UNCERTAIN, APPROVED, REJECTED, EXPIRED, CANCELLED, FAILED. Un timeout o respuesta ilegible deja el pago en UNCERTAIN (no se reintenta el cobro); el estado EXPIRED solo lo fija el proveedor (expiración de 45 min configurable).
- Al aprobarse, la venta pasa de `ABIERTA` a `PAGADA` con forma de pago `NEQUI` y descuenta stock una sola vez. Nunca se factura. Si no es posible (p. ej. sin stock), el pago queda con `requiere_revision`.
- Solo se guardan los últimos 4 dígitos del celular; no se registran secretos ni teléfonos en logs.
- Configuración (variables de entorno, vacías por defecto; la app arranca sin ellas): `NEQUI_ENABLED`, `NEQUI_ENVIRONMENT` (solo `SANDBOX`; los hosts productivos `api.nequi.com`/`oauth.nequi.com` se rechazan), `NEQUI_BASE_URL`, `NEQUI_AUTH_URL`, `NEQUI_CLIENT_ID`, `NEQUI_CLIENT_SECRET`. Hosts sandbox vistos en el portal: `https://api.sandbox.nequi.com/` y `https://oauth.sandbox.nequi.com/`.
- Pendiente de contrato: adaptador `NequiGateway`, formato del teléfono y moneda, validación/firma del webhook y el servicio de **reverso** (obligatorio para certificar; no está aún en la interfaz).
- Pruebas manuales requeridas para certificar: pago aprobado, rechazado, expirado a los 45 min, número sin Nequi y reverso.
- La concurrencia real solo la garantizan el bloqueo de fila y los índices únicos de PostgreSQL; las pruebas unitarias usan un gateway simulado y no la demuestran.

---

## Generación del ejecutable JAR

Genera el artefacto ejecutable con Maven Wrapper:

```bash
# Linux/macOS
./mvnw clean package

# Windows
mvnw.cmd clean package
```

El artefacto generado queda en `target/` con nombre `inventory-backend-<version>.jar`.

Para ejecutarlo:

```bash
java -jar target/inventory-backend-*.jar
```

---

## Instalación directa en servidor

Estas instrucciones dejan el backend corriendo como servicio `systemd` en Debian/Ubuntu. La aplicación ya soporta esta modalidad con `.env` y un `jar` empaquetado.

### 1. Instalar dependencias base

```bash
sudo apt update
sudo apt install -y openjdk-17-jdk-headless postgresql-client curl
java -version
```

> Si PostgreSQL también vivirá en el mismo servidor, instala además `postgresql` y crea la base `SERVI`.

### 2. Empaquetar la aplicación

```bash
./mvnw package -DskipTests
```

El artefacto generado queda en `target/` con nombre `inventory-backend-<version>.jar`.

### 3. Crear estructura de despliegue

```bash
sudo useradd --system --home /opt/inventory-backend --shell /usr/sbin/nologin inventory
sudo mkdir -p /opt/inventory-backend /var/lib/inventory-backend/reports-storage /var/lib/inventory-backend/product-images
sudo chown -R inventory:inventory /opt/inventory-backend /var/lib/inventory-backend

sudo cp "$(find target -maxdepth 1 -name 'inventory-backend-*.jar' ! -name '*.original' | head -n1)" /opt/inventory-backend/app.jar
sudo cp .env.production /opt/inventory-backend/.env.production
sudo chown inventory:inventory /opt/inventory-backend/app.jar /opt/inventory-backend/.env.production
sudo chmod 640 /opt/inventory-backend/.env.production
```

### 4. Configurar variables

Edita `/opt/inventory-backend/.env.production` con valores reales:

```env
DB_URL=jdbc:postgresql://127.0.0.1:5432/SERVI
DB_USER=postgres
DB_PASSWORD=tu_password
JWT_SECRET=tu_secreto_jwt_muy_seguro_de_64_chars_o_mas
APP_CORS_ORIGINS=https://tu-frontend.com
DDL_AUTO=validate
SERVER_PORT=8080
REPORTS_STORAGE_PATH=/var/lib/inventory-backend/reports-storage
PRODUCT_IMAGES_STORAGE_PATH=/var/lib/inventory-backend/product-images
PRODUCT_IMAGES_MAX_FILE_SIZE=5242880
MULTIPART_MAX_FILE_SIZE=10MB
MULTIPART_MAX_REQUEST_SIZE=10MB
```

El directorio `PRODUCT_IMAGES_STORAGE_PATH` debe existir o ser creable por el usuario del servicio y debe residir en almacenamiento persistente (no en `/tmp`, el directorio del JAR ni un filesystem efímero). Conserva ese volumen al actualizar la aplicación. Flyway aplica `V10__add_product_image_path.sql`; en producción la migración añade una columna nullable y conserva los productos existentes. Las imágenes se sirven desde Spring Boot, por lo que Nginx no requiere una ruta especial para ellas.

### 5. Registrar el servicio

El repositorio incluye una unidad base en `deploy/inventory-backend.service`.

```bash
sudo cp deploy/inventory-backend.service /etc/systemd/system/inventory-backend.service
sudo systemctl daemon-reload
sudo systemctl enable --now inventory-backend
```

### 6. Verificar

```bash
sudo systemctl status inventory-backend --no-pager
curl http://localhost:8080/actuator/health
curl http://localhost:8080/actuator/health/readiness
```

### 7. Logs

```bash
journalctl -u inventory-backend -f
```

---

## Despliegue automático con GitHub Actions

El repositorio incluye:

- `deploy/remote-deploy.sh`: script de despliegue remoto seguro para Linux.
- `.github/workflows/deploy.yml`: workflow que valida el backend y actualiza el servidor por SSH cuando hay `push` a `master` con cambios relevantes.

### Requisitos del servidor para este flujo

1. El repositorio debe existir ya clonado en la ruta configurada en `DEPLOY_PATH`.
2. El servidor debe tener `git`, `bash`, `curl`, `openssh-client`, `systemd` y **JDK 17**.
3. La configuración privada debe vivir fuera del control de versiones, por ejemplo:
  - `/opt/inventory-backend/.env.production`
   - `/opt/inventory-backend/config/application-production.properties`
4. El usuario de despliegue debe poder ejecutar `systemctl restart inventory-backend`, `systemctl is-active inventory-backend`, `systemctl status inventory-backend` y `journalctl -u inventory-backend` vía `sudo` sin contraseña.

### Qué hace el workflow

1. Arranca PostgreSQL en GitHub Actions.
2. Ejecuta `./mvnw --batch-mode clean verify`.
3. Sube el script de despliegue al servidor por SSH.
4. Verifica que la ruta remota sea un clon del repositorio correcto y que no haya cambios locales controlados.
5. Hace `git fetch`, actualiza exactamente al commit del workflow y compila el JAR en el servidor.
6. Reemplaza `app.jar` solo si la compilación fue correcta.
7. Reinicia únicamente `inventory-backend`.
8. Verifica `systemctl`, el proceso, el puerto y `http://127.0.0.1:8080/actuator/health/readiness`.

### Nota sobre rollback

El script implementa rollback básico del `app.jar` y del commit anterior únicamente cuando el despliegue no incluye cambios en `src/main/resources/db/migration/`.

Si el commit despliega migraciones Flyway, el rollback automático se desactiva para evitar inconsistencias de esquema.

---

## API Endpoints principales

### Autenticación (público)

| Método | Ruta | Descripción |
|---|---|---|
| POST | `/auth/login` | Obtener JWT |
| POST | `/auth/register` | Registrar usuario (admin) |

### Productos

| Método | Ruta | Rol requerido |
|---|---|---|
| GET | `/api/products/listar` | ADMIN, TECNICO, CLIENTE |
| POST | `/api/products/agregar` | ADMIN |
| PUT | `/api/products/actualizar/{id}` | ADMIN |
| DELETE | `/api/products/eliminar` | ADMIN |

### Ventas, Órdenes, Clientes, Reportes…

Ver documentación completa en [Swagger UI](#swagger-ui).

---

## Swagger UI

Con la aplicación corriendo, accede a:

```
http://localhost:8080/swagger-ui.html
http://localhost:8080/v3/api-docs
```

---

## Estructura del proyecto

```
src/main/java/com/inventory/
├── config/           # SecurityConfig, WebConfig, inicializadores
├── controller/       # Controladores REST (20 controladores)
├── dto/              # Data Transfer Objects
├── exception/        # Manejadores de excepciones globales
├── model/            # Entidades JPA
├── repository/       # Repositorios Spring Data JPA
├── service/          # Lógica de negocio
└── util/             # JwtFilter, JwtUtil, helpers

src/main/resources/
├── application.properties   # Configuración principal
├── db/migration/             # Scripts SQL (Flyway-ready)
└── reports/                  # Plantillas JasperReports (.jrxml)
```

---

## Base de datos

- Motor: **PostgreSQL 14+**
- Nombre por defecto: `SERVI`
- `spring.jpa.hibernate.ddl-auto=update` en desarrollo (crea/actualiza tablas automáticamente)
- Scripts de migración en `scripts/`:
  - `v2_venta_cliente_fk.sql`
  - `v3_rbac_expansion.sql`

---

## Producción

1. Configurar variables de entorno en el servidor.
2. Cambiar `DDL_AUTO=validate`.
3. Generar secreto JWT seguro: `openssl rand -base64 64`.
4. Asegurarse de que `APP_CORS_ORIGINS` apunte al dominio del frontend.
5. Verificar `http://localhost:8080/actuator/health/readiness`.
6. Registrar el backend como servicio `systemd` cuando aplique.
7. Activar HTTPS mediante un proxy inverso (Nginx, Traefik, etc.).
8. Para inicializar una base de datos sin cuentas, definir `APP_BOOTSTRAP_ADMIN_PASSWORD` en el entorno seguro del servicio antes del primer arranque. La cuenta `ADMIN` solo se crea si esa variable está configurada y la cuenta aún no existe. `APP_BOOTSTRAP_TECHNICIAN_PASSWORD` es opcional y crea la cuenta inicial `TECNICO`; no hay contraseñas predeterminadas. No guardar estos valores en el repositorio y retirar las variables de inicialización después de crear las cuentas.

---

## Licencia

MIT
