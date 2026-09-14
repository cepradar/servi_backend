---
name: security-audit
description: Revisar cambios de seguridad en SERVIPRADA, especialmente autenticación, autorización, JWT, roles, permisos, exposición de datos, endpoints y configuración sensible.
---

# SERVIPRADA Security Audit

## Objetivo

Evaluar que las modificaciones no introduzcan vulnerabilidades ni debiliten los controles existentes.

---

## Autenticación

Comprobar:

- endpoints correctamente protegidos;
- JWT validado;
- firma verificada;
- expiración verificada;
- usuario correctamente identificado;
- cuentas inactivas rechazadas cuando corresponda.

---

## Autorización

Comprobar:

- permiso requerido;
- `@PreAuthorize`;
- authorities existentes;
- permisos activos;
- roles;
- rutas públicas y privadas.

No considerar autenticación equivalente a autorización.

---

## JWT

Buscar:

- secretos hardcodeados;
- logs de tokens;
- claims inseguros;
- validaciones omitidas;
- algoritmos incorrectos;
- expiración deshabilitada;
- aceptación de tokens inválidos.

---

## API

Comprobar:

- endpoints públicos accidentales;
- exposición excesiva de datos;
- IDs sin autorización;
- operaciones administrativas sin protección;
- respuestas que contienen información sensible.

---

## Usuarios

Comprobar:

- passwords;
- hash;
- activación/desactivación;
- roles;
- permisos;
- profile pictures;
- exposición de datos internos.

---

## Base de datos

Buscar:

- consultas vulnerables;
- acceso sin autorización;
- falta de validación;
- datos sensibles en logs;
- cambios de esquema inseguros.

---

## Configuración

Buscar:

- secretos hardcodeados;
- credenciales;
- URLs sensibles;
- debug habilitado;
- endpoints Actuator expuestos innecesariamente;
- configuraciones de desarrollo en producción.

---

## Logs

Nunca permitir logs de:

- passwords;
- JWT completos;
- JWT_SECRET;
- credenciales;
- información sensible.

---

## Debug endpoints

Cualquier endpoint de diagnóstico debe ser:

- temporal cuando sea posible;
- limitado al entorno local/desarrollo;
- protegido;
- imposible de utilizar para obtener secretos.

No crear endpoints de debug de seguridad como solución permanente.

---

## Cambios de seguridad

Cuando una tarea cambie seguridad:

1. identificar comportamiento anterior;
2. identificar comportamiento nuevo;
3. comprobar endpoints afectados;
4. comprobar permisos;
5. comprobar tokens;
6. revisar pruebas;
7. revisar posibles regresiones.

---

## Criterio de rechazo

Considerar el cambio inseguro si para hacerlo funcionar es necesario:

- desactivar Spring Security;
- eliminar `@PreAuthorize`;
- aceptar tokens sin validación;
- exponer secretos;
- confiar exclusivamente en validaciones del frontend;
- hacer público un endpoint privado.