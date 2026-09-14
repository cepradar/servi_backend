# SERVIPRADA Backend — GitHub Copilot Instructions

## 1. Contexto del proyecto

Este repositorio contiene el backend de SERVIPRADA.

Tipo de aplicación:

- API REST monolítica.
- Backend desarrollado con Spring Boot.
- Persistencia mediante Spring Data JPA / Hibernate.
- Base de datos PostgreSQL.
- Migraciones mediante Flyway.
- Autenticación mediante JWT.
- Autorización mediante Spring Security con RBAC granular basado en roles y permisos.
- Generación de reportes PDF mediante JasperReports y OpenPDF.
- Build mediante Maven.
- Java 17.

La clase principal de arranque es:

`InventoryManagementApplication.java`

La estructura existente del proyecto tiene prioridad sobre cualquier implementación genérica sugerida por Copilot.

---

## 2. Regla principal

Antes de modificar código existente, analizar la implementación actual y reutilizarla siempre que sea posible.

No reemplazar, refactorizar o alterar lógica existente cuando la solicitud pueda resolverse mediante un cambio localizado.

Prioridades:

1. Mantener compatibilidad con el comportamiento existente.
2. Realizar el cambio mínimo necesario.
3. Reutilizar servicios, repositorios, DTOs, utilidades y configuraciones existentes.
4. Evitar duplicación de lógica.
5. Evitar introducir dependencias nuevas sin necesidad real.
6. Evitar refactorizaciones no solicitadas.

No asumir que una implementación genérica de Spring Boot es mejor que la implementación existente en SERVIPRADA.

---

## 3. Arquitectura

Respetar la arquitectura existente:

Controller
→ Service
→ Repository
→ Entity / Database

Reglas:

- Los Controllers manejan HTTP, validación de entrada y composición de respuestas.
- La lógica de negocio debe permanecer en Services.
- Los Repository encapsulan acceso a datos.
- Las Entities representan persistencia y relaciones.
- Los DTOs se utilizan cuando corresponde para contratos de entrada/salida.
- No colocar consultas SQL directamente en Controllers.
- No colocar reglas de negocio complejas en Controllers.
- No acceder directamente al Repository desde un Controller cuando exista un Service apropiado.
- Reutilizar Services existentes antes de crear nuevos.

---

## 4. Seguridad

La seguridad es una parte crítica del sistema.

Tecnologías existentes:

- Spring Security.
- JWT.
- RBAC.
- Roles.
- Permisos granulares.
- `JwtUtil`.
- `JwtFilter`.
- `UsuarioService`.
- `PermissionService`.

Reglas:

- No desactivar autenticación para solucionar errores.
- No eliminar `@PreAuthorize` para solucionar errores de autorización.
- No convertir endpoints privados en públicos sin una solicitud explícita.
- No devolver tokens, secretos, contraseñas ni credenciales en respuestas o logs.
- Nunca registrar `JWT_SECRET`.
- Nunca almacenar contraseñas en texto plano.
- No modificar el flujo JWT sin revisar generación, validación y filtro.
- No modificar permisos sin considerar usuarios, roles y tokens existentes.
- Cualquier cambio de seguridad debe analizar su impacto sobre endpoints existentes.

---

## 5. JWT

La generación y validación de JWT debe mantenerse centralizada.

Componentes relevantes:

- `JwtUtil`
- `JwtFilter`
- `UsuarioService`
- `UserController`
- `SecurityConfig`

El sistema utiliza:

- `JWT_SECRET`
- `JWT_EXPIRATION_MS`
- algoritmo HS512
- claims relacionados con permisos

No crear una segunda implementación independiente de JWT.

No duplicar la lógica de generación o validación de tokens en Controllers o Services adicionales.

---

## 6. RBAC y permisos

El modelo de autorización utiliza:

- Usuario
- Rol
- Permisos
- RolePermission
- PermissionService

Los endpoints pueden utilizar:

`@PreAuthorize("hasAuthority('...')")`

Al crear un endpoint nuevo:

1. Determinar si requiere autenticación.
2. Determinar el permiso necesario.
3. Reutilizar permisos existentes.
4. Crear un permiso nuevo solamente cuando sea necesario.
5. Proteger el endpoint explícitamente.
6. Verificar que el permiso llegue correctamente a `Authentication`.
7. Agregar o actualizar pruebas de seguridad.

No usar simplemente roles cuando ya existe un modelo de permisos granulares.

---

## 7. Base de datos

Base de datos:

PostgreSQL.

Persistencia:

Spring Data JPA / Hibernate.

Migraciones:

Flyway.

Reglas:

- No utilizar `ddl-auto=create` ni `create-drop` como solución.
- No modificar la estructura de producción directamente desde Entity.
- Los cambios estructurales deben considerar una migración Flyway.
- Verificar relaciones y constraints antes de modificar entidades.
- Revisar consultas y relaciones existentes antes de agregar nuevas.
- Evitar N+1 queries.
- No realizar consultas adicionales innecesarias dentro de ciclos.
- Utilizar paginación para consultas potencialmente grandes.
- Mantener nombres y convenciones de base de datos existentes.

---

## 8. Compatibilidad de API

Los endpoints existentes deben considerarse contratos.

Antes de modificar:

- URL.
- Método HTTP.
- parámetros.
- estructura JSON.
- nombres de campos.
- códigos HTTP.
- permisos.

determinar el impacto sobre el frontend y otros consumidores.

Preferir cambios compatibles hacia atrás cuando sea posible.

No renombrar campos o endpoints sin una solicitud explícita.

---

## 9. Manejo de errores

Mantener el mecanismo de manejo de excepciones existente.

No crear diferentes formatos de error sin necesidad.

Cuando exista un handler global, utilizarlo.

Los errores deben:

- ser comprensibles,
- devolver códigos HTTP apropiados,
- no exponer stack traces,
- no exponer información sensible,
- mantener consistencia entre endpoints.

---

## 10. Validación

Validar entradas externas.

Aplicar validaciones a:

- request bodies,
- parámetros,
- identificadores,
- filtros,
- campos obligatorios,
- rangos,
- formatos.

No confiar en que el frontend siempre enviará datos válidos.

---

## 11. Configuración

La configuración se maneja mediante perfiles y variables de entorno.

Entre las variables relevantes se encuentran:

- `DB_URL`
- credenciales de base de datos
- `JWT_SECRET`
- `JWT_EXPIRATION_MS`

No introducir secretos directamente en el código.

No publicar secretos en logs.

No sustituir variables de entorno por valores hardcodeados.

---

## 12. Desarrollo y producción

Mantener separación entre entornos.

Los cambios de desarrollo no deben romper producción.

No modificar configuraciones productivas para solucionar problemas exclusivamente locales.

Cuando un comportamiento deba existir solamente en desarrollo:

- utilizar perfil/configuración apropiado,
- dejarlo claramente identificado,
- impedir que quede accidentalmente expuesto en producción.

---

## 13. Testing

Toda nueva funcionalidad relevante debe considerar pruebas.

Como mínimo revisar:

- caso exitoso,
- validaciones,
- caso no encontrado,
- autorización,
- errores de negocio relevantes.

Cuando se modifique seguridad:

- probar acceso autenticado,
- probar acceso no autenticado,
- probar permiso correcto,
- probar permiso insuficiente.

No crear tests artificiales únicamente para aumentar cobertura.

---

## 14. Dependencias

Antes de añadir una dependencia:

1. Verificar si la funcionalidad ya existe.
2. Verificar si Spring Boot o una dependencia existente ya proporciona la solución.
3. Considerar impacto en mantenimiento.
4. Evitar dependencias que dupliquen funcionalidad.

No actualizar versiones principales del stack como parte de una tarea funcional salvo solicitud explícita.

---

## 15. Reportes

Los reportes utilizan JasperReports y OpenPDF.

No reemplazar JasperReports por otra biblioteca sin solicitud explícita.

Al modificar reportes:

- revisar el template JRXML,
- revisar parámetros,
- revisar consultas,
- revisar datasource,
- revisar generación PDF,
- revisar compatibilidad con los servicios existentes.

---

## 16. Logging y observabilidad

Utilizar logging apropiado.

No registrar:

- contraseñas,
- JWT completos,
- JWT_SECRET,
- credenciales,
- información sensible.

Preferir identificadores y contexto técnico útil.

Antes de añadir logging de depuración, considerar si podría terminar activo en producción.

---

## 17. Cambios sensibles

Se considera cambio sensible:

- autenticación,
- autorización,
- JWT,
- roles,
- permisos,
- usuarios,
- migraciones,
- entidades,
- relaciones,
- contratos API,
- configuración de producción.

Para estos cambios, primero analizar el impacto y luego implementar.

---

## 18. Forma de trabajo esperada de Copilot

Antes de editar:

1. Identificar los archivos relevantes.
2. Revisar implementaciones existentes.
3. Determinar qué componentes pueden reutilizarse.
4. Determinar impacto.
5. Implementar el cambio mínimo.
6. Revisar compilación.
7. Revisar pruebas.
8. Revisar cambios generados.
9. Informar archivos modificados y posibles efectos.

No realizar modificaciones masivas sin relación con la solicitud.

No reformatear archivos completos sin necesidad.

No realizar refactorizaciones oportunistas.

---

## 19. Criterio de finalización

Una tarea está terminada cuando:

- la funcionalidad solicitada está implementada,
- la arquitectura existente fue respetada,
- la seguridad fue revisada,
- la compilación no presenta errores relevantes,
- las pruebas aplicables pasan,
- no se introdujeron cambios innecesarios,
- se documentaron los cambios relevantes.

---

## 20. Regla final

Cuando exista conflicto entre una convención genérica de Spring Boot y una implementación ya establecida en SERVIPRADA, conservar la implementación de SERVIPRADA salvo que la tarea solicite explícitamente cambiarla.