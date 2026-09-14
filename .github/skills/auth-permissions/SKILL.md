---
name: auth-permissions
description: Gestionar permisos granulares de SERVIPRADA, incluyendo PermissionService, Permisos, RolePermission, @PreAuthorize y permisos efectivos por rol.
---

# SERVIPRADA Permissions

## Componentes

Revisar siempre:

- `PermissionService`
- `Permisos`
- `RolePermission`
- `RolePermissionRepository`
- Controllers relacionados
- `UsuarioService`
- `JwtFilter`
- `JwtUtil`

---

## Principio

SERVIPRADA utiliza autorización granular.

Preferir:

`hasAuthority('PERMISO')`

sobre controles manuales basados solamente en roles cuando exista un permiso adecuado.

---

## Crear un permiso

Antes de crear un permiso nuevo:

1. buscar permisos existentes;
2. verificar si existe uno equivalente;
3. verificar naming;
4. verificar asignación a roles;
5. verificar uso desde frontend;
6. verificar si debe formar parte del JWT.

No crear permisos duplicados.

---

## Asignación a roles

Al modificar asignaciones:

- revisar RolePermission;
- revisar permisos activos;
- revisar roles;
- considerar `permissionsVersion`;
- revisar invalidación o actualización de tokens.

No eliminar permisos existentes sin evaluar impacto.

---

## Endpoint protegido

Nuevo endpoint:

1. identificar funcionalidad;
2. identificar permiso;
3. utilizar `@PreAuthorize`;
4. probar usuario autenticado;
5. probar usuario sin permiso.

---

## PermissionService

Mantener la lógica de permisos centralizada.

No duplicar consultas de permisos en múltiples Services.

Si existe un helper del PermissionService, reutilizarlo.

---

## Permisos inactivos

Los permisos desactivados no deben considerarse efectivos.

Revisar siempre el estado de:

- permiso;
- relación rol-permiso.

---

## Consistencia

Cuando se modifica el modelo de permisos revisar:

- base de datos;
- entidades;
- repositories;
- PermissionService;
- JWT;
- `@PreAuthorize`;
- frontend si consume permisos.

---

## Auditoría

Cambios en permisos o asignaciones deben considerar el sistema de auditoría existente.

Registrar:

- quién realizó el cambio;
- qué cambió;
- cuándo;
- contexto necesario.

No almacenar secretos.

---

## Prohibiciones

No:

- eliminar protección para facilitar pruebas;
- reemplazar permisos por roles sin justificación;
- hacer endpoints públicos por conveniencia;
- duplicar lógica de autorización;
- ignorar permisos desactivados.