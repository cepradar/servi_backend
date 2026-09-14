---
name: reports-generate
description: Crear, modificar y depurar reportes PDF de SERVIPRADA utilizando JasperReports, JRXML, JasperReportService, ReportTemplateService, ReportStorageService y OpenPDF.
---

# SERVIPRADA Reporting

## Tecnologías

- JasperReports
- JRXML
- OpenPDF

Componentes relevantes:

- `JasperReportService`
- `ReportTemplateService`
- `ReportStorageService`
- templates en `resources/reports`

---

## Flujo

Antes de modificar un reporte identificar:

1. template JRXML;
2. datasource;
3. consulta;
4. parámetros;
5. servicio que genera el reporte;
6. almacenamiento;
7. respuesta HTTP o archivo final.

---

## JRXML

Antes de cambiar un template:

- revisar parámetros;
- revisar fields;
- revisar variables;
- revisar expresiones;
- revisar tipos;
- revisar estilos;
- revisar subreportes.

No modificar parámetros sin revisar quién los envía.

---

## Datos

Evitar consultas ineficientes.

Para reportes grandes:

- revisar paginación cuando corresponda;
- evitar cargar objetos innecesarios;
- revisar joins;
- revisar filtros.

---

## PDF

Mantener el flujo existente de generación.

No sustituir JasperReports por otra tecnología.

No introducir OpenPDF de otra forma si el proyecto ya tiene una estrategia definida.

---

## Errores

Cuando un reporte falla:

1. determinar si falla JRXML;
2. determinar si falla consulta;
3. determinar si falla parámetro;
4. determinar si falla compilación;
5. determinar si falla generación;
6. determinar si falla almacenamiento;
7. determinar si falla entrega.

No solucionar errores de reportes cambiando varias capas simultáneamente.

---

## Testing

Verificar:

- generación;
- parámetros;
- datos;
- PDF resultante;
- nombres de archivo;
- errores de datos vacíos;
- seguridad del endpoint;
- manejo de errores.