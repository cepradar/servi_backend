---
name: db-migrations
description: Crear, revisar y mantener migraciones PostgreSQL/Flyway de SERVIPRADA sin romper entidades, datos, relaciones ni despliegues existentes.
---

# SERVIPRADA Database Migrations

## Tecnologías

- PostgreSQL
- JPA/Hibernate
- Flyway

Las migraciones son la fuente controlada para modificaciones estructurales de base de datos en entornos gestionados mediante Flyway.

---

## Antes de crear una migración

Revisar:

- Entity;
- Repository;
- Service;
- relaciones;
- migraciones existentes;
- constraints;
- índices;
- datos existentes.

No asumir que una tabla está vacía.

---

## Naming

Respetar exactamente la convención existente de las migraciones.

Ejemplo:

`V7__descripcion.sql`

No introducir otra convención.

---

## Cambios estructurales

Considerar:

- CREATE TABLE;
- ALTER TABLE;
- columnas;
- tipos;
- NOT NULL;
- DEFAULT;
- FK;
- UNIQUE;
- índices;
- constraints.

Cada cambio debe considerar datos existentes.

---

## Migraciones destructivas

Tener especial cuidado con:

- DROP TABLE;
- DROP COLUMN;
- borrar datos;
- cambiar tipos;
- eliminar constraints.

No ejecutar cambios destructivos sin justificación explícita.

---

## Entity y migración

Cuando una Entity cambia estructuralmente:

1. identificar diferencia de esquema;
2. crear migración cuando corresponda;
3. verificar que JPA y PostgreSQL coincidan;
4. verificar validación del esquema.

No confiar exclusivamente en Hibernate para producción.

---

## Datos iniciales

Cuando una funcionalidad requiere datos de catálogo:

- determinar si deben estar en migración;
- garantizar idempotencia cuando sea necesaria;
- evitar duplicados.

---

## Desarrollo

El entorno local puede tener configuraciones diferentes.

No usar cambios de `ddl-auto` como sustituto de migraciones de producción.

---

## Seguridad

No incluir:

- contraseñas reales;
- JWT secrets;
- credenciales;
- información sensible real.

---

## Testing

Toda migración debe revisarse para:

- instalación desde cero;
- actualización desde una versión existente;
- integridad de relaciones;
- compatibilidad con entidades;
- datos previamente existentes.

---

## Regla crítica

Nunca solucionar un problema de esquema eliminando una migración existente que ya forma parte de una secuencia utilizada por otros entornos.

Crear una nueva migración correctiva cuando corresponda.