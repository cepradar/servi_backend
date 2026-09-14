---
name: users-management
description: Gestionar usuarios de SERVIPRADA incluyendo creación, edición, activación, desactivación, roles, permisos indirectos y profile picture respetando la seguridad existente.
---

# SERVIPRADA User Management

## Componentes

Revisar:

- `User`
- `UsuarioService`
- `UserManagementController`
- repositories de usuarios
- `Rol`
- `PermissionService`
- JWT
- configuración relacionada con profile pictures

---

## Operaciones

Puede incluir:

- crear usuario;
- consultar usuario;
- editar usuario;
- activar;
- desactivar;
- asignar rol;
- modificar perfil;
- administrar profile picture;
- asignar sede.

Revisar la implementación existente antes de crear métodos nuevos.

---

## Contraseñas

Nunca:

- guardar contraseña en texto plano;
- devolver password en respuestas;
- registrar password en logs;
- aceptar password como parte de una respuesta de consulta.

Utilizar el mecanismo de hashing existente.

No introducir un mecanismo paralelo de hashing.

---

## Cuenta activa

Antes de permitir autenticación o acciones protegidas, respetar los flags de cuenta existentes.

No reactivar automáticamente usuarios como parte de otras operaciones.

---

## Roles

Al cambiar el rol:

- revisar permisos efectivos;
- revisar JWT;
- revisar `permissionsVersion`;
- revisar posibilidad de tokens antiguos;
- revisar autorización posterior.

---

## Profile Picture

Al modificar la imagen de perfil:

- respetar almacenamiento existente;
- validar tipo/tamaño si ya existe política;
- evitar guardar archivos arbitrarios sin validación;
- no exponer rutas internas del servidor.

No cambiar estrategia de almacenamiento sin solicitud explícita.

---

## Seguridad de respuestas

Nunca devolver innecesariamente:

- password hash;
- secretos;
- tokens;
- información interna de seguridad;
- datos de auditoría que no correspondan al consumidor.

Preferir DTOs apropiados.

---

## Eliminación

Preferir desactivación cuando la arquitectura actual utiliza cuentas activas/inactivas.

No eliminar físicamente usuarios sin verificar dependencias y reglas del sistema.

---

## Testing

Probar:

- creación;
- edición;
- activación;
- desactivación;
- rol;
- contraseña;
- usuario inexistente;
- usuario no autorizado;
- usuario autenticado sin permiso.