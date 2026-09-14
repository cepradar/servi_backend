---
name: springboot-backend
description: Desarrollar y modificar funcionalidades del backend SERVIPRADA respetando su arquitectura Spring Boot, Java 17, Maven, JPA, PostgreSQL, seguridad existente y convenciones del proyecto.
---

# SERVIPRADA Spring Boot Backend

## Cuándo utilizar esta skill

Utilizar esta skill cuando la tarea implique:

- crear endpoints,
- modificar Controllers,
- modificar Services,
- crear Services,
- modificar Repositories,
- crear DTOs,
- modificar entidades,
- implementar lógica de negocio,
- corregir errores del backend,
- agregar funcionalidades REST,
- refactorizar código existente cuando sea explícitamente solicitado.

---

## Stack obligatorio

- Java 17
- Spring Boot 3.4.1
- Maven
- Spring Data JPA
- Hibernate
- PostgreSQL
- Flyway
- Spring Security
- JWT
- JasperReports
- OpenPDF

No cambiar este stack como parte de una tarea funcional.

---

## Arquitectura

Mantener:

Controller
→ Service
→ Repository
→ Database

Cuando se utilicen DTOs:

Controller
→ DTO
→ Service
→ Repository
→ Entity

Evitar acceso directo Controller → Repository cuando exista un Service apropiado.

---

## Controllers

Los Controllers deben:

- definir endpoints,
- recibir requests,
- validar entradas,
- invocar Services,
- devolver respuestas HTTP.

Los Controllers no deben:

- contener lógica de negocio compleja,
- ejecutar múltiples consultas manualmente,
- implementar reglas de autorización manuales que ya maneja Spring Security,
- contener lógica duplicada.

---

## Services

Los Services deben contener:

- reglas de negocio,
- validaciones de negocio,
- coordinación entre repositories,
- transacciones cuando corresponda.

Reutilizar Services existentes antes de crear nuevos.

Antes de crear un Service revisar:

- servicios relacionados,
- métodos reutilizables,
- dependencias existentes.

---

## Repositories

Utilizar Spring Data JPA cuando sea suficiente.

Antes de crear una consulta nueva:

1. buscar métodos existentes;
2. verificar si la consulta puede reutilizarse;
3. considerar paginación;
4. revisar rendimiento;
5. revisar relaciones JPA.

Evitar consultas repetitivas dentro de loops.

---

## Entities

Antes de modificar una Entity:

- revisar referencias,
- revisar relaciones,
- revisar DTOs,
- revisar repositories,
- revisar Services,
- determinar si requiere migración Flyway.

No realizar cambios estructurales de base de datos sin considerar la migración correspondiente.

---

## DTOs

Usar DTOs cuando exista una razón de seguridad, desacoplamiento o contrato API.

No exponer directamente entidades completas cuando esto pueda:

- exponer información sensible,
- provocar serialización de relaciones innecesarias,
- romper el contrato existente.

---

## Transacciones

Usar `@Transactional` cuando una operación implique múltiples modificaciones que deban ser atómicas.

No añadir `@Transactional` indiscriminadamente.

Revisar primero si la operación existente ya se encuentra dentro de una transacción.

---

## Implementación

Antes de escribir código:

- localizar implementación existente,
- entender flujo,
- reutilizar componentes,
- implementar mínimo cambio.

Después:

- revisar imports,
- revisar excepciones,
- revisar seguridad,
- revisar consultas,
- revisar pruebas.

---

## Prohibiciones

No:

- crear nuevas capas innecesariamente;
- introducir patrones de diseño sin necesidad;
- cambiar nombres globalmente;
- migrar a otro framework;
- cambiar versión de Java;
- cambiar versión de Spring Boot;
- eliminar código existente no relacionado;
- agregar dependencias porque sean "más modernas".

---

## Resultado esperado

Las modificaciones deben parecer una continuación natural del código actual de SERVIPRADA, no una aplicación Spring Boot independiente.