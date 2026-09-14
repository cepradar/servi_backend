---
name: roles-management
description: Desarrollar y mantener la administración de roles de SERVIPRADA, incluyendo Rol, permisos, permissionsVersion, endpoints y reglas de autorización.
---

# SERVIPRADA Role Management

## Componentes

Revisar:

- `Rol`
- `RolesController`
- repositories de roles
- `PermissionService`
- `RolePermission`
- repositorios de RolePermission
- auditoría
- `UsuarioService`
- JWT

---

## Operaciones

La administración de roles puede incluir:

- listar,
- consultar,
- crear,
- editar,
- activar/desactivar,
- asignar permisos,
- retirar permisos.

Antes de implementar una operación revisar si ya existe parcialmente.

---

## permissionsVersion

`permissionsVersion` forma parte del mecanismo de versionado relacionado con permisos.

Cuando se modifica una asignación de permisos:

1. identificar usuarios/roles afectados;
2. incrementar o actualizar la versión según la implementación actual;
3. determinar comportamiento sobre tokens existentes;
4. revisar validación de permisos;
5. revisar pruebas.

No modificar el mecanismo de versionado sin analizar JWT.

---

## Validaciones

Validar:

- nombre de rol,
- duplicados,
- estado,
- permisos enviados,
- existencia de permisos.

No permitir inconsistencias de relaciones.

---

## Seguridad

Las operaciones administrativas sobre roles deben estar protegidas.

No utilizar autenticación únicamente cuando el endpoint requiere autorización administrativa.

---

## Auditoría

Los cambios relevantes sobre roles y permisos deben ser auditables cuando el mecanismo existente lo contemple.

---

## API

No cambiar contratos existentes sin necesidad.

Mantener:

- métodos HTTP,
- rutas,
- estructura JSON,
- códigos HTTP,
- nombres de campos.

---

## Testing

Probar:

- creación;
- edición;
- permisos;
- duplicados;
- usuario autorizado;
- usuario no autorizado;
- usuario autenticado sin permiso.
- usuario no autenticado.