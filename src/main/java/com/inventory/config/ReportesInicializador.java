package com.inventory.config;

import com.inventory.model.ReportTemplate;
import com.inventory.repository.ReportTemplateRepository;
import com.inventory.service.JasperReportService;
import com.inventory.service.ReportStorageService;
import net.sf.jasperreports.engine.JRException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Inicializa las plantillas del sistema (factura y orden de servicio) en la base de datos
 * al arrancar la aplicación. Solo crea los registros si no existen previamente.
 */
@Configuration
public class ReportesInicializador {

    private static final Logger log = LoggerFactory.getLogger(ReportesInicializador.class);

    @Bean
    public CommandLineRunner initReportTemplates(
            ReportTemplateRepository repository,
            ReportStorageService storageService,
            JasperReportService jasperService) {
        return args -> {
            initSystemTemplate(
                repository, storageService, jasperService,
                    "Plantilla Sistema - Factura",
                    ReportTemplate.TipoReporte.FACTURA,
                ReportTemplate.ModuloReporte.VENTAS,
                ReportTemplate.TipoDocumento.FACTURA_VENTA,
                    "reports/factura.jrxml",
                    "system_factura.jrxml",
                    "Plantilla oficial del sistema para la generación de facturas de venta"
            );
            initSystemTemplate(
                repository, storageService, jasperService,
                "Plantilla Sistema - Factura Electrónica",
                ReportTemplate.TipoReporte.FACTURA_ELECTRONICA,
                ReportTemplate.ModuloReporte.VENTAS,
                ReportTemplate.TipoDocumento.FACTURA_ELECTRONICA,
                "reports/factura_electronica.jrxml",
                "system_factura_electronica.jrxml",
                "Plantilla oficial para la factura electrónica de venta"
            );
            initSystemTemplate(
                repository, storageService, jasperService,
                    "Plantilla Sistema - Orden de Servicio",
                    ReportTemplate.TipoReporte.ORDEN_SERVICIO,
                ReportTemplate.ModuloReporte.ORDENES,
                ReportTemplate.TipoDocumento.ORDEN_SERVICIO,
                    "reports/orden_servicio.jrxml",
                    "system_orden_servicio.jrxml",
                    "Plantilla oficial del sistema para la generación de órdenes de servicio"
            );
        };
    }

    private void initSystemTemplate(
            ReportTemplateRepository repository,
            ReportStorageService storageService,
            JasperReportService jasperService,
            String nombre,
            ReportTemplate.TipoReporte tipo,
            ReportTemplate.ModuloReporte modulo,
            ReportTemplate.TipoDocumento tipoDocumento,
            String classpathResource,
            String storageFilename,
            String descripcion) {
        byte[] bundledContent = loadFromClasspath(classpathResource);
        if (bundledContent == null) {
            log.error("No se encontró plantilla del sistema en classpath: {}", classpathResource);
            return;
        }

        try {
            jasperService.compileJrxml(bundledContent);
            Optional<ReportTemplate> existingTemplate = repository.findByNombre(nombre);
            if (existingTemplate.isEmpty()) {
                storageService.saveFile(bundledContent, storageFilename);
                ReportTemplate template = new ReportTemplate();
                template.setNombre(nombre);
                template.setTipoReporte(tipo);
                template.setModulo(modulo);
                template.setTipoDocumento(tipoDocumento);
                template.setDescripcion(descripcion);
                template.setArchivoJrxmlNombre(storageFilename);
                template.setActivo(true);
                template.setEsSistema(true);
                template.setCreadoPor("sistema");
                template.setFechaActualizacion(LocalDateTime.now());
                repository.save(template);
                log.info("Plantilla del sistema inicializada en BD: {}", nombre);
                return;
            }

            ReportTemplate template = existingTemplate.get();
            String previousJasper = template.getArchivoJasperNombre();
            boolean storedJrxmlIsValid = false;
            if (template.getArchivoJrxmlNombre() != null
                    && storageService.fileExists(template.getArchivoJrxmlNombre())) {
                try {
                    jasperService.compileJrxml(storageService.readFile(template.getArchivoJrxmlNombre()));
                    storedJrxmlIsValid = true;
                } catch (Exception invalidStoredTemplate) {
                    log.warn("La plantilla '{}' almacenada no compila; se restaurará desde la versión de la app: {}",
                            nombre, invalidStoredTemplate.getMessage());
                }
            }

            if (!storedJrxmlIsValid) {
                storageService.saveFile(bundledContent, storageFilename);
                template.setArchivoJrxmlNombre(storageFilename);
                template.setFechaActualizacion(LocalDateTime.now());
            }
            template.setArchivoJasperNombre(null);
            template.setTipoReporte(tipo);
            template.setModulo(modulo);
            template.setTipoDocumento(tipoDocumento);
            template.setEsSistema(true);
            if (template.getDescripcion() == null || template.getDescripcion().isBlank()) {
                template.setDescripcion(descripcion);
            }
            if (template.getActivo() == null) template.setActivo(true);
            repository.save(template);

            if (previousJasper != null) {
                try {
                    storageService.deleteFile(previousJasper);
                } catch (Exception e) {
                    log.warn("No se pudo limpiar el JASPER anterior de '{}': {}", nombre, e.getMessage());
                }
            }
        } catch (JRException e) {
            log.error("La plantilla empaquetada '{}' no compila: {}", classpathResource, e.getMessage(), e);
        } catch (Exception e) {
            log.error("Error al inicializar la plantilla del sistema '{}': {}", nombre, e.getMessage(), e);
        }
    }

    private byte[] loadFromClasspath(String resource) {
        try (InputStream is = getClass().getClassLoader().getResourceAsStream(resource)) {
            if (is == null) return null;
            return is.readAllBytes();
        } catch (Exception e) {
            log.error("Error leyendo classpath resource {}: {}", resource, e.getMessage());
            return null;
        }
    }
}
