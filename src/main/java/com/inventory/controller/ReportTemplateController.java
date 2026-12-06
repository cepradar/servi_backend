package com.inventory.controller;

import com.inventory.dto.ReportTemplateDto;
import com.inventory.service.ReportTemplateService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * Controlador REST para la gestión de plantillas de reportes.
 * Todas las rutas están bajo /api/reportes.
 */
@RestController
@RequestMapping("/api/reportes")
public class ReportTemplateController {

    private final ReportTemplateService reportTemplateService;

    public ReportTemplateController(ReportTemplateService reportTemplateService) {
        this.reportTemplateService = reportTemplateService;
    }

    /**
     * Lista todas las plantillas de reportes.
     */
    @GetMapping
    @PreAuthorize("hasAnyAuthority('reports.read','report_template_list')")
    public ResponseEntity<List<ReportTemplateDto>> listar() {
        return ResponseEntity.ok(reportTemplateService.listarTodos());
    }

    /**
     * Obtiene una plantilla por ID.
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('reports.read','report_template_read')")
    public ResponseEntity<ReportTemplateDto> obtener(@PathVariable Long id) {
        return ResponseEntity.ok(reportTemplateService.obtenerPorId(id));
    }

    /**
     * Sube una plantilla nueva en formato .jrxml.
     * Soporta los campos nuevos de módulo y tipoDocumento.
     */
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('ADMIN') and hasAnyAuthority('reports.upload','report_template_create')")
    public ResponseEntity<ReportTemplateDto> subir(
            @RequestParam("nombre") String nombre,
            @RequestParam(value = "tipoReporte", required = false) String tipoReporte,
            @RequestParam(value = "modulo", required = false) String modulo,
            @RequestParam(value = "tipoDocumento", required = false) String tipoDocumento,
            @RequestParam(value = "descripcion", required = false) String descripcion,
            @RequestParam("archivo") MultipartFile archivo,
            Authentication authentication) {
        try {
            String username = authentication.getName();
            ReportTemplateDto result = reportTemplateService.subirPlantilla(
                    nombre, tipoReporte, modulo, tipoDocumento, descripcion, archivo, username);
            return ResponseEntity.ok(result);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().build();
        } catch (Exception e) {
            return ResponseEntity.internalServerError().build();
        }
    }

    /**
     * Descarga el archivo .jrxml de una plantilla.
     */
    @GetMapping("/{id}/download/jrxml")
    @PreAuthorize("hasAnyAuthority('reports.download','report_template_download')")
    public ResponseEntity<byte[]> descargarJrxml(@PathVariable Long id) {
        try {
            byte[] bytes = reportTemplateService.descargarJrxml(id);
            ReportTemplateDto dto = reportTemplateService.obtenerPorId(id);
            String filename = (dto.getArchivoJrxmlNombre() != null ? dto.getArchivoJrxmlNombre() : "plantilla.jrxml");

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_XML);
            headers.setContentDisposition(ContentDisposition.attachment().filename(filename).build());
            return ResponseEntity.ok().headers(headers).body(bytes);
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().build();
        } catch (Exception e) {
            return ResponseEntity.internalServerError().build();
        }
    }

    /**
     * Descarga el archivo .jasper precompilado de una plantilla.
     */
    @GetMapping("/{id}/download/jasper")
    @PreAuthorize("hasAnyAuthority('reports.download','report_template_download')")
    public ResponseEntity<byte[]> descargarJasper(@PathVariable Long id) {
        try {
            byte[] bytes = reportTemplateService.descargarJasper(id);
            ReportTemplateDto dto = reportTemplateService.obtenerPorId(id);
            String filename = (dto.getArchivoJasperNombre() != null ? dto.getArchivoJasperNombre() : "plantilla.jasper");

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
            headers.setContentDisposition(ContentDisposition.attachment().filename(filename).build());
            return ResponseEntity.ok().headers(headers).body(bytes);
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().build();
        } catch (Exception e) {
            return ResponseEntity.internalServerError().build();
        }
    }

    /**
     * Genera una vista previa PDF con datos de muestra.
     */
    @GetMapping("/{id}/preview")
    @PreAuthorize("hasAnyAuthority('reports.preview','report_template_preview')")
    public ResponseEntity<byte[]> preview(@PathVariable Long id) {
        try {
            byte[] pdfBytes = reportTemplateService.previewPlantilla(id);
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_PDF);
            headers.setContentDisposition(ContentDisposition.inline().filename("preview.pdf").build());
            return ResponseEntity.ok().headers(headers).body(pdfBytes);
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().build();
        } catch (Exception e) {
            return ResponseEntity.internalServerError().build();
        }
    }

    /**
     * Actualiza metadata de una plantilla (nombre, descripción, tipo).
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('reports.update','report_template_update')")
    public ResponseEntity<ReportTemplateDto> actualizar(@PathVariable Long id,
                                                         @RequestBody ReportTemplateDto dto) {
        try {
            return ResponseEntity.ok(reportTemplateService.actualizarMetadata(id, dto));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().build();
        }
    }

    /** Actualiza metadatos y reemplaza el JRXML de una plantilla en una sola operación. */
    @PutMapping(value = "/{id}/archivo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyAuthority('reports.update','report_template_update')")
    public ResponseEntity<?> actualizarArchivo(
            @PathVariable Long id,
            @RequestParam("nombre") String nombre,
            @RequestParam(value = "tipoReporte", required = false) String tipoReporte,
            @RequestParam(value = "descripcion", required = false) String descripcion,
            @RequestParam("archivo") MultipartFile archivo) {
        ReportTemplateDto dto = new ReportTemplateDto();
        dto.setNombre(nombre);
        dto.setTipoReporte(tipoReporte);
        dto.setDescripcion(descripcion);
        try {
            return ResponseEntity.ok(reportTemplateService.actualizarConArchivo(id, dto, archivo));
        } catch (IllegalArgumentException | net.sf.jasperreports.engine.JRException e) {
            return ResponseEntity.badRequest().body(java.util.Map.of("message", e.getMessage()));
        } catch (org.springframework.web.server.ResponseStatusException e) {
            return ResponseEntity.status(e.getStatusCode()).body(java.util.Map.of("message", e.getReason()));
        } catch (Exception e) {
            return ResponseEntity.internalServerError().build();
        }
    }

    /**
     * Activa o desactiva una plantilla.
     */
    @PatchMapping("/{id}/estado")
    @PreAuthorize("hasAnyAuthority('reports.toggle','reports.update','report_template_update')")
    public ResponseEntity<ReportTemplateDto> cambiarEstado(@PathVariable Long id,
                                                            @RequestParam boolean activo) {
        try {
            return ResponseEntity.ok(reportTemplateService.cambiarEstado(id, activo));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().build();
        }
    }

    /**
     * Elimina una plantilla (solo no-sistema).
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('reports.delete','report_template_delete')")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        try {
            reportTemplateService.eliminar(id);
            return ResponseEntity.ok().build();
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
        } catch (IllegalStateException e) {
            return ResponseEntity.badRequest().build();
        } catch (Exception e) {
            return ResponseEntity.internalServerError().build();
        }
    }
}
