---

name: auth-permissions
description: Gestionar la autorización granular de SERVIPRADA mediante PermissionService, Permisos, RolePermission, @PreAuthorize, permisos efectivos por rol y contextos funcionales con datos auxiliares.
-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------

# SERVIPRADA Permissions

## Objetivo

SERVIPRADA utiliza un modelo de autorización granular basado en permisos funcionales.

La autorización debe garantizar que:

* cada funcionalidad esté protegida por el permiso correspondiente;
* las operaciones de una misma funcionalidad respeten sus permisos existentes;
* los permisos sean efectivos según rol, estado y configuración actual;
* los datos auxiliares necesarios para una funcionalidad puedan ser consumidos sin requerir permisos administrativos adicionales;
* no se creen permisos innecesarios para cada catálogo auxiliar;
* no se modifique globalmente el conjunto de authorities del usuario para resolver dependencias funcionales;
* frontend y backend mantengan una interpretación consistente de los permisos.

---

# Componentes

Revisar siempre, cuando sean relevantes:

* `PermissionService`
* `Permisos`
* `RolePermission`
* `RolePermissionRepository`
* Controllers relacionados
* Services relacionados
* `UsuarioService`
* `JwtFilter`
* `JwtUtil`
* configuración de Spring Security
* entidades relacionadas con seguridad
* migraciones Flyway relacionadas con permisos
* frontend que consume o evalúa permisos
* mecanismo de `permissionsVersion`, si existe

No asumir cómo funciona la autorización.

Primero inspeccionar la implementación existente.

---

# Principio de autorización

SERVIPRADA utiliza autorización basada en permisos.

Preferir:

```java
@PreAuthorize("hasAuthority('PERMISO')")
```

sobre controles manuales basados únicamente en roles cuando exista un permiso adecuado.

Los permisos deben representar **funcionalidades u operaciones de negocio**, no necesariamente cada tabla, catálogo o recurso técnico utilizado internamente.

---

# Permiso funcional

Un permiso funcional representa la capacidad de ejecutar una operación dentro del sistema.

Ejemplo:

```text
CLIENTES_VER
CLIENTES_CREAR
CLIENTES_EDITAR
CLIENTES_ELIMINAR
```

Conceptualmente:

```text
CLIENTES_CREAR
    ↓
Crear cliente
```

El permiso no debe interpretarse como autorización administrativa sobre todos los recursos utilizados internamente durante esa operación.

Por ejemplo:

```text
CLIENTES_CREAR
```

NO significa:

```text
administrar tipos de documento
administrar ciudades
administrar tipos de cliente
```

---

# Operaciones independientes

Cuando el catálogo de permisos existente diferencia operaciones, respetar esa separación.

Ejemplo:

```text
GET    /clientes
    → CLIENTES_VER

POST   /clientes
    → CLIENTES_CREAR

PUT    /clientes/{id}
    → CLIENTES_EDITAR

DELETE /clientes/{id}
    → CLIENTES_ELIMINAR
```

No asumir que:

```text
CLIENTES_CREAR
```

otorga automáticamente:

```text
CLIENTES_EDITAR
CLIENTES_ELIMINAR
```

ni modificar esa relación salvo que el modelo existente explícitamente lo establezca.

---

# Crear un permiso

Antes de crear un permiso nuevo:

1. buscar permisos existentes;
2. verificar si existe uno equivalente;
3. verificar naming;
4. verificar asignación a roles;
5. verificar estado activo/inactivo;
6. verificar uso desde frontend;
7. verificar cómo llega al JWT;
8. verificar si `PermissionService` ya lo contempla;
9. verificar si el problema puede resolverse reutilizando un permiso funcional existente.

No crear permisos duplicados.

## Regla importante

NO crear nuevos permisos únicamente porque una funcionalidad necesita consultar catálogos auxiliares.

Por ejemplo, si existe:

```text
CLIENTES_CREAR
```

no crear automáticamente:

```text
TIPOS_DOCUMENTO_VER
CIUDADES_VER
TIPOS_CLIENTE_VER
```

solamente para permitir que el formulario de clientes cargue sus opciones.

---

# Contexto funcional

Cuando una funcionalidad necesita múltiples datos auxiliares para funcionar, utilizar un **endpoint de contexto funcional**.

Ejemplo:

```http
GET /clientes/form-data
```

protegido mediante:

```java
@PreAuthorize("hasAuthority('CLIENTES_CREAR')")
```

cuando el contexto corresponda al formulario de creación.

El endpoint puede devolver:

```json
{
  "tiposDocumento": [],
  "ciudades": [],
  "tiposCliente": [],
  "estados": []
}
```

La estructura real debe adaptarse a los DTOs y convenciones existentes del proyecto.

---

# Regla fundamental de contexto funcional

La autorización debe corresponder a:

> La funcionalidad que el usuario está utilizando.

No necesariamente a:

> Cada tabla o catálogo del que proviene la información.

Ejemplo:

```text
Usuario
  ↓
CLIENTES_CREAR
  ↓
GET /clientes/form-data
  ↓
┌───────────────────────┐
│ tiposDocumento        │
│ ciudades              │
│ tiposCliente          │
│ estados               │
└───────────────────────┘
  ↓
Formulario crear cliente
```

El usuario puede consumir esa información porque está autorizado para utilizar la funcionalidad de creación de clientes.

---

# No crear permisos auxiliares

No solucionar este problema agregando permisos como:

```text
TIPOS_DOCUMENTO_VER
CIUDADES_VER
TIPOS_CLIENTE_VER
ESTADOS_VER
```

si esos permisos no forman parte del modelo existente y solamente se requieren para construir un formulario.

La autorización debe reutilizar el permiso funcional existente.

---

# No modificar authorities globales

Nunca resolver dependencias funcionales agregando permisos auxiliares al usuario.

NO convertir:

```text
CLIENTES_CREAR
```

en:

```text
CLIENTES_CREAR
TIPOS_DOCUMENTO_VER
CIUDADES_VER
TIPOS_CLIENTE_VER
```

dentro del JWT o de las `GrantedAuthority`.

La autorización implícita debe existir únicamente en el contexto funcional.

Ejemplo correcto:

```text
CLIENTES_CREAR
    → autorizado para /clientes/form-data
```

Ejemplo incorrecto:

```text
CLIENTES_CREAR
    → autorizado globalmente para /tipos-documento
```

---

# Administración vs consumo

Diferenciar:

```text
Administrar catálogo
```

de:

```text
Consumir catálogo como parte de una funcionalidad.
```

Ejemplo:

```text
POST /tipos-documento
PUT /tipos-documento/{id}
DELETE /tipos-documento/{id}
```

pueden continuar protegidos por los permisos administrativos existentes.

Mientras:

```text
GET /clientes/form-data
```

puede devolver los tipos de documento necesarios para crear un cliente utilizando:

```text
CLIENTES_CREAR
```

Esto NO concede:

```text
crear tipos de documento
editar tipos de documento
eliminar tipos de documento
```

---

# Endpoints de contexto

Al revisar una funcionalidad, determinar si necesita información auxiliar para:

* mostrar una vista;
* crear;
* editar;
* seleccionar relaciones;
* llenar `select`;
* llenar `autocomplete`;
* mostrar estados;
* cargar opciones;
* realizar validaciones del formulario.

Cuando varios requests independientes sean necesarios únicamente para construir una funcionalidad, evaluar un endpoint de contexto.

Ejemplos:

```text
/clientes/form-data
/clientes/view-data
/clientes/{id}/form-data
/productos/form-data
/ordenes/form-data
/usuarios/form-data
```

Utilizar la convención de nombres existente en el proyecto.

No crear endpoints nuevos si ya existe una solución equivalente.

---

# Contextos por operación

Los datos auxiliares pueden depender de la operación.

Ejemplo:

```text
CLIENTES_VER
    ↓
datos necesarios para visualizar

CLIENTES_CREAR
    ↓
datos necesarios para crear

CLIENTES_EDITAR
    ↓
datos necesarios para editar

CLIENTES_ELIMINAR
    ↓
normalmente no necesita datos auxiliares
```

Si creación y edición requieren exactamente los mismos datos, evitar duplicar lógica.

Si necesitan datos diferentes, separar los contextos cuando sea necesario.

---

# Endpoint de visualización

Una vista puede requerir información auxiliar adicional.

Ejemplo:

```text
GET /clientes/view-data
```

Debe estar protegido por el permiso funcional correspondiente:

```java
@PreAuthorize("hasAuthority('CLIENTES_VER')")
```

El endpoint debe devolver únicamente la información necesaria para representar esa vista.

---

# Endpoint de creación

Para formularios de creación:

```text
GET /clientes/form-data
```

debe estar protegido por:

```java
@PreAuthorize("hasAuthority('CLIENTES_CREAR')")
```

cuando ese sea el permiso funcional existente.

Debe contener toda la información necesaria para que el frontend pueda construir correctamente el formulario.

---

# Endpoint de edición

Para formularios de edición:

```text
GET /clientes/{id}/form-data
```

debe utilizar:

```java
@PreAuthorize("hasAuthority('CLIENTES_EDITAR')")
```

cuando corresponda.

Debe devolver:

* información necesaria del registro;
* catálogos necesarios;
* opciones necesarias;
* relaciones necesarias;
* demás datos requeridos por el formulario.

No exigir permisos administrativos adicionales sobre los catálogos utilizados.

---

# Eliminación

No crear contextos innecesarios para eliminación.

Si eliminar solamente requiere:

```text
DELETE /clientes/{id}
```

mantener:

```java
@PreAuthorize("hasAuthority('CLIENTES_ELIMINAR')")
```

No devolver catálogos si la operación no los necesita.

---

# Reutilización de Services

Los endpoints de contexto deben reutilizar Services existentes.

Ejemplo:

```text
ClienteController
    ↓
ClienteService
    ↓
TipoDocumentoService
CiudadService
TipoClienteService
EstadoService
```

No duplicar:

* queries;
* lógica de negocio;
* acceso a repositories;
* mapeos;
* reglas de validación.

Si existe un Service especializado para un catálogo, reutilizarlo.

---

# PermissionService

Mantener la lógica de permisos centralizada.

No duplicar consultas de permisos en múltiples Services.

Si existe un helper del `PermissionService`, reutilizarlo.

No implementar verificaciones manuales diferentes en cada Controller cuando Spring Security y el mecanismo existente ya resuelven la autorización.

---

# Endpoint protegido

Para cualquier nuevo endpoint:

1. identificar la funcionalidad;
2. identificar la operación;
3. buscar el permiso funcional existente;
4. utilizar `@PreAuthorize`;
5. verificar si requiere contexto funcional;
6. identificar datos auxiliares necesarios;
7. probar usuario autorizado;
8. probar usuario sin permiso.

Ejemplo:

```java
@PreAuthorize("hasAuthority('CLIENTES_CREAR')")
@GetMapping("/clientes/form-data")
public ClienteFormDataResponse getFormData() {
    ...
}
```

---

# Endpoints compuestos

Identificar endpoints que actualmente devuelvan información de múltiples dominios.

Ejemplo:

```text
GET /clientes/formulario
```

que devuelve:

```text
clientes
tiposDocumento
ciudades
tiposCliente
estados
```

Antes de modificarlo, determinar si:

1. representa un único contexto funcional;
2. ya tiene un permiso adecuado;
3. puede mantenerse;
4. debe convertirse en un endpoint de contexto;
5. existe riesgo de devolver información innecesaria.

No dividir endpoints automáticamente.

No crear permisos nuevos únicamente porque la respuesta contiene datos de múltiples recursos.

---

# Dependencias entre Controllers

No asumir que una funcionalidad necesita consumir directamente los endpoints administrativos de otra funcionalidad.

Evitar:

```text
ClientesController
    ↓
GET /tipos-documento
    ↓
permiso administrativo de configuración
```

cuando esos datos solamente son necesarios para construir el formulario de clientes.

Preferir:

```text
ClientesController
    ↓
GET /clientes/form-data
    ↓
Services internos
    ├── TipoDocumentoService
    ├── CiudadService
    └── TipoClienteService
```

El endpoint de contexto debe utilizar el permiso de Clientes correspondiente.

---

# Seguridad del contexto funcional

Un endpoint de contexto debe devolver solamente información necesaria para la funcionalidad.

No utilizarlo como mecanismo para exponer todos los catálogos del sistema.

Ejemplo correcto:

```text
/clientes/form-data
```

devuelve:

```text
tiposDocumento
ciudades
tiposCliente
```

si son necesarios para Clientes.

Ejemplo incorrecto:

```text
/clientes/form-data
```

devuelve todos los catálogos existentes en Configuración.

Aplicar el principio de mínimo acceso también a los datos retornados.

---

# Permisos inactivos

Los permisos desactivados no deben considerarse efectivos.

Revisar siempre el estado de:

* permiso;
* relación `RolePermission`;
* rol, si aplica;
* cualquier estado adicional utilizado por el sistema.

No implementar excepciones que permitan acceder a funcionalidades cuando el permiso correspondiente está inactivo.

---

# Asignación a roles

Al modificar asignaciones:

* revisar `RolePermission`;
* revisar permisos activos;
* revisar roles;
* considerar `permissionsVersion`;
* revisar invalidación o actualización de tokens;
* revisar comportamiento del JWT.

No eliminar permisos existentes sin evaluar impacto.

---

# JWT y GrantedAuthority

Cuando se modifique el modelo de permisos, revisar:

* `JwtUtil`;
* `JwtFilter`;
* creación del JWT;
* extracción de permisos;
* `GrantedAuthority`;
* `permissionsVersion`;
* refresco/invalidez de tokens.

No asumir que un cambio en base de datos modifica inmediatamente las authorities de un token existente.

No agregar permisos auxiliares al JWT para resolver problemas de formularios.

---

# Frontend

Revisar cómo el frontend consume los datos.

Cuando exista un endpoint de contexto funcional, preferir:

```text
GET /clientes/form-data
```

en lugar de múltiples requests independientes para construir el mismo formulario, cuando sea arquitectónicamente apropiado.

Ejemplo:

```text
Antes:

GET /clientes
GET /tipos-documento
GET /ciudades
GET /tipos-cliente
GET /estados

Después:

GET /clientes/form-data
```

Esto reduce:

* requests;
* dependencias entre módulos;
* problemas de `403`;
* acoplamiento entre permisos;
* lógica distribuida de autorización.

No modificar la UX innecesariamente.

---

# No confiar solamente en frontend

El frontend puede ocultar:

* botones;
* módulos;
* acciones;

según permisos.

Pero el backend debe continuar siendo la autoridad final.

Nunca eliminar `@PreAuthorize` únicamente porque el frontend ya controla la visibilidad.

---

# Auditoría de Controllers

Cuando se solicite una revisión de autorización, NO modificar inmediatamente los Controllers.

Primero realizar una auditoría.

Para cada endpoint determinar:

1. Controller;
2. ruta;
3. método HTTP;
4. funcionalidad;
5. operación;
6. permiso actual;
7. permiso funcional esperado;
8. datos auxiliares requeridos;
9. endpoints auxiliares actualmente utilizados;
10. riesgo de `403` por permisos cruzados;
11. necesidad de endpoint de contexto.

---

# Matriz de autorización

Para cambios relevantes, construir una matriz:

| Funcionalidad | Operación | Permiso existente | Endpoint principal    | Datos auxiliares | Contexto funcional       |
| ------------- | --------- | ----------------- | --------------------- | ---------------- | ------------------------ |
| Clientes      | Ver       | CLIENTES_VER      | GET /clientes         | ...              | /clientes/view-data      |
| Clientes      | Crear     | CLIENTES_CREAR    | POST /clientes        | ...              | /clientes/form-data      |
| Clientes      | Editar    | CLIENTES_EDITAR   | PUT /clientes/{id}    | ...              | /clientes/{id}/form-data |
| Clientes      | Eliminar  | CLIENTES_ELIMINAR | DELETE /clientes/{id} | No requerido     | No aplica                |

Los nombres son ejemplos.

Utilizar siempre los permisos reales encontrados en el proyecto.

La matriz NO implica crear permisos nuevos.

Su objetivo es relacionar:

```text
permiso funcional
        ↓
operación
        ↓
contexto necesario
```

---

# Pruebas de autorización

Para cada funcionalidad modificada probar como mínimo:

### Usuario autorizado

Tiene el permiso funcional:

```text
CLIENTES_CREAR
```

Debe poder:

```text
GET /clientes/form-data
POST /clientes
```

y obtener todos los datos auxiliares necesarios.

No necesita permisos administrativos adicionales sobre los catálogos utilizados.

---

### Usuario sin permiso

No tiene:

```text
CLIENTES_CREAR
```

Debe recibir:

```text
403 Forbidden
```

en:

```text
GET /clientes/form-data
POST /clientes
```

---

### Usuario con permiso administrativo del catálogo

Puede administrar el catálogo mediante sus endpoints correspondientes, pero eso no debe conceder automáticamente acceso a Clientes.

---

### Independencia

Tener:

```text
CLIENTES_CREAR
```

no debe permitir:

```text
POST /tipos-documento
PUT /tipos-documento/{id}
DELETE /tipos-documento/{id}
```

salvo que el usuario tenga los permisos administrativos correspondientes.

---

# Consistencia

Cuando se modifica el modelo de permisos revisar:

* base de datos;
* entidades;
* repositories;
* `PermissionService`;
* `RolePermission`;
* JWT;
* `JwtFilter`;
* `@PreAuthorize`;
* Controllers;
* Services;
* frontend;
* migraciones Flyway;
* auditoría.

---

# Auditoría

Cambios en permisos o asignaciones deben considerar el sistema de auditoría existente.

Registrar, según las capacidades actuales del proyecto:

* quién realizó el cambio;
* qué cambió;
* cuándo;
* contexto necesario.

No almacenar:

* contraseñas;
* tokens;
* secretos;
* credenciales;
* información sensible innecesaria.

---

# Migraciones

Si realmente es necesario modificar datos del catálogo de permisos:

1. revisar migraciones Flyway existentes;
2. mantener consistencia con el historial;
3. evitar duplicados;
4. no eliminar permisos existentes sin analizar impacto;
5. documentar cambios;
6. verificar asignaciones a roles.

Si el problema puede resolverse sin modificar el catálogo de permisos, preferir esa solución.

---

# Principio de mínimo acoplamiento

Los módulos no deben depender de los endpoints administrativos de otros módulos únicamente para obtener información auxiliar.

Preferir:

```text
Funcionalidad
    ↓
Contexto funcional
    ↓
Services
    ↓
Repositories
```

sobre:

```text
Funcionalidad A
    ↓
Endpoint de administración B
    ↓
Permiso de B
```

cuando B solamente proporciona datos auxiliares.

---

# Prohibiciones

No:

* eliminar protección para facilitar pruebas;
* reemplazar permisos por roles sin justificación;
* hacer endpoints públicos por conveniencia;
* duplicar lógica de autorización;
* ignorar permisos desactivados;
* crear permisos nuevos solamente para catálogos auxiliares;
* agregar permisos auxiliares automáticamente al JWT;
* modificar globalmente las `GrantedAuthority` para solucionar dependencias de formularios;
* conceder permisos administrativos implícitos;
* eliminar endpoints administrativos existentes sin justificación;
* duplicar queries o lógica de Services;
* usar permisos administrativos de otro módulo únicamente para obtener datos auxiliares;
* modificar la lógica de negocio sin necesidad;
* cambiar la API existente sin evaluar compatibilidad con frontend;
* ocultar un `403` desde frontend sin solucionar la causa real.

---

# Regla de decisión

Cuando exista un problema de permisos al cargar información auxiliar:

```text
¿El usuario tiene permiso para la funcionalidad principal?
        │
        ├── NO → 403
        │
        └── SÍ
             ↓
      ¿La información auxiliar es
      necesaria para esa funcionalidad?
             │
             ├── NO → mantener autorización independiente
             │
             └── SÍ
                  ↓
          usar/crear contexto funcional
                  ↓
          proteger con el permiso
          de la funcionalidad
```

No crear un nuevo permiso salvo que exista una necesidad real de negocio que no pueda representarse correctamente con los permisos existentes.

---

# Resultado esperado

El diseño final debe permitir:

```text
CLIENTES_CREAR
      ↓
/clientes/form-data
      ↓
todos los datos estrictamente necesarios
      ↓
formulario de creación
```

sin convertir:

```text
CLIENTES_CREAR
```

en un permiso administrativo global.

La autorización debe ser:

* granular;
* funcional;
* independiente entre módulos;
* segura;
* reutilizable;
* compatible con el catálogo de permisos existente;
* coherente entre backend y frontend;
* sin proliferación innecesaria de permisos.

---
