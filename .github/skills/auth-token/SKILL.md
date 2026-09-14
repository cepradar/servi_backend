---
name: auth-token
description: Implementar, modificar, depurar y revisar autenticación JWT en SERVIPRADA utilizando JwtUtil, JwtFilter, Spring Security y los claims existentes sin romper compatibilidad.
---

# SERVIPRADA JWT

## Componentes principales

La implementación existente utiliza principalmente:

- `JwtUtil`
- `JwtFilter`
- `UsuarioService`
- `SecurityConfig`
- `UserController`

Antes de modificar autenticación, revisar estos componentes.

---

## Flujo esperado

Login:

Usuario
→ Controller
→ autenticación
→ generación JWT
→ respuesta

Request protegido:

Request
→ JwtFilter
→ lectura Authorization
→ validación JWT
→ creación Authentication
→ autorización
→ Controller

No crear una segunda cadena de autenticación.

---

## Claims

El sistema puede utilizar claims relacionados con:

- identidad del usuario,
- rol,
- permisos (`perms`),
- versión de permisos.

Respetar los claims actuales.

No cambiar nombres de claims sin revisar todos los consumidores.

---

## Permisos en JWT

El sistema puede utilizar permisos almacenados en el token para evitar consultas de BD innecesarias.

Cuando se modifique:

- generación de permisos,
- validación de permisos,
- `permissionsVersion`,
- fallback a BD,

revisar el flujo completo.

No eliminar mecanismos de compatibilidad con tokens anteriores sin evaluar impacto.

---

## JWT_SECRET

El secreto debe proceder de configuración segura.

Nunca:

- hardcodear el secreto,
- imprimirlo,
- devolverlo,
- almacenarlo en repositorio,
- incluirlo en logs.

Para HS512 exigir una clave suficientemente robusta.

---

## Expiración

Utilizar la configuración existente:

`JWT_EXPIRATION_MS`

No introducir expiraciones hardcodeadas.

---

## Error de firma

Cuando exista un error de firma JWT:

1. verificar `JWT_SECRET`;
2. verificar el proceso que generó el token;
3. verificar el proceso que valida el token;
4. verificar perfil activo;
5. verificar variables de entorno;
6. verificar si el token fue generado con otro secreto.

No solucionar un error de firma deshabilitando la validación.

---

## Tokens antiguos

Si se modifica la estructura de claims:

- considerar compatibilidad con tokens existentes;
- utilizar fallback cuando esté implementado;
- considerar `permissionsVersion`;
- no invalidar arbitrariamente todos los usuarios.

---

## Seguridad

Nunca:

- aceptar JWT sin firma;
- omitir la validación de firma;
- omitir expiración;
- usar algoritmos inseguros para solucionar errores;
- crear endpoints que devuelvan tokens de otros usuarios.

---

## Debug

Las tareas de depuración deben preferir:

- logs seguros,
- pruebas automatizadas,
- inspección controlada de claims.

No crear endpoints de debug JWT permanentes.

Cualquier endpoint temporal de inspección debe:

- existir solamente para desarrollo;
- estar protegido o limitado al perfil local;
- no exponer secretos;
- no quedar habilitado en producción.

---

## Testing

Toda modificación JWT debe considerar:

- token válido,
- token expirado,
- token inválido,
- token con firma incorrecta,
- usuario autenticado,
- permisos adecuados,
- permisos insuficientes.