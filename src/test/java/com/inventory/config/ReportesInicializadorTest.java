package com.inventory.config;

import com.inventory.model.ReportTemplate;
import com.inventory.repository.ReportTemplateRepository;
import com.inventory.service.JasperReportService;
import com.inventory.service.ReportStorageService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.file.Path;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ReportesInicializadorTest {

    @TempDir
    Path storagePath;

    @Test
    void reparaPlantillaInvalidaYCreaFacturaElectronicaEnGestion() throws Exception {
        ReportTemplateRepository repository = mock(ReportTemplateRepository.class);
        ReportStorageService storage = new ReportStorageService();
        ReflectionTestUtils.setField(storage, "storagePath", storagePath.toString());
        JasperReportService jasper = new JasperReportService(storage);

        ReportTemplate invalidOrderTemplate = new ReportTemplate();
        invalidOrderTemplate.setNombre("Plantilla Sistema - Orden de Servicio");
        invalidOrderTemplate.setArchivoJrxmlNombre("system_orden_servicio.jrxml");
        storage.saveFile("<jasperReport/>".getBytes(), "system_orden_servicio.jrxml");
        when(repository.findByNombre("Plantilla Sistema - Orden de Servicio"))
                .thenReturn(Optional.of(invalidOrderTemplate));
        when(repository.findByNombre("Plantilla Sistema - Factura")).thenReturn(Optional.empty());
        when(repository.findByNombre("Plantilla Sistema - Factura Electrónica"))
                .thenReturn(Optional.empty());
        when(repository.save(any(ReportTemplate.class))).thenAnswer(invocation -> invocation.getArgument(0));

        new ReportesInicializador().initReportTemplates(repository, storage, jasper).run();

        assertTrue(jasper.compileJrxml(storage.readFile("system_orden_servicio.jrxml")) != null);
        org.mockito.ArgumentCaptor<ReportTemplate> saved = org.mockito.ArgumentCaptor.forClass(ReportTemplate.class);
        org.mockito.Mockito.verify(repository, org.mockito.Mockito.times(3)).save(saved.capture());
        ReportTemplate invoice = saved.getAllValues().stream()
                .filter(template -> "Plantilla Sistema - Factura Electrónica".equals(template.getNombre())
                        || template.getTipoReporte() == ReportTemplate.TipoReporte.FACTURA_ELECTRONICA)
                .findFirst().orElseThrow();
        assertEquals(ReportTemplate.TipoReporte.FACTURA_ELECTRONICA, invoice.getTipoReporte());
        assertEquals(ReportTemplate.TipoDocumento.FACTURA_ELECTRONICA, invoice.getTipoDocumento());
        assertEquals(ReportTemplate.ModuloReporte.VENTAS, invoice.getModulo());
    }
}