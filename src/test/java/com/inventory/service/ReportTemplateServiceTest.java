package com.inventory.service;

import com.inventory.dto.ReportTemplateDto;
import com.inventory.model.ReportTemplate;
import com.inventory.repository.ReportTemplateRepository;
import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JasperReport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReportTemplateServiceTest {

    @Mock
    private ReportTemplateRepository repository;

    @Mock
    private ReportStorageService storageService;

    @Mock
    private JasperReportService jasperService;

    @InjectMocks
    private ReportTemplateService service;

    @Test
    void reemplazaJrxmlSoloDespuesDeCompilarlo() throws Exception {
        ReportTemplate template = new ReportTemplate();
        template.setNombre("Plantilla sistema");
        template.setArchivoJrxmlNombre("anterior.jrxml");
        template.setArchivoJasperNombre("anterior.jasper");
        when(repository.findById(8L)).thenReturn(Optional.of(template));
        when(jasperService.compileJrxml(any(byte[].class))).thenReturn(org.mockito.Mockito.mock(JasperReport.class));
        when(storageService.saveFile(any(byte[].class), anyString())).thenAnswer(invocation -> invocation.getArgument(1));
        when(repository.save(any(ReportTemplate.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ReportTemplateDto metadata = new ReportTemplateDto();
        metadata.setNombre("Plantilla actualizada");
        var archivo = new MockMultipartFile("archivo", "orden_actualizada.jrxml", "application/xml", "<jasperReport/>".getBytes());

        ReportTemplateDto result = service.actualizarConArchivo(8L, metadata, archivo);

        assertEquals("Plantilla actualizada", result.getNombre());
        assertEquals("orden_actualizada.jrxml", result.getArchivoJrxmlNombre().substring(result.getArchivoJrxmlNombre().indexOf('_') + 1));
        assertNull(template.getArchivoJasperNombre());
        verify(storageService).deleteFile("anterior.jrxml");
        verify(storageService).deleteFile("anterior.jasper");
    }

    @Test
    void noReemplazaLaPlantillaSiElJrxmlNoCompila() throws Exception {
        ReportTemplate template = new ReportTemplate();
        template.setArchivoJrxmlNombre("anterior.jrxml");
        when(repository.findById(8L)).thenReturn(Optional.of(template));
        when(jasperService.compileJrxml(any(byte[].class))).thenThrow(new JRException("JRXML inválido"));

        assertThrows(JRException.class, () -> service.actualizarConArchivo(
                8L, new ReportTemplateDto(),
                new MockMultipartFile("archivo", "nuevo.jrxml", "application/xml", "<bad/>".getBytes())));

        verify(storageService, never()).saveFile(any(byte[].class), anyString());
        verify(repository, never()).save(any(ReportTemplate.class));
    }
}