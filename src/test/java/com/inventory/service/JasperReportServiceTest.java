package com.inventory.service;

import net.sf.jasperreports.engine.JasperReport;
import net.sf.jasperreports.engine.data.JRBeanCollectionDataSource;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class JasperReportServiceTest {

    @Test
    void compilesEveryBuiltInJrxmlTemplate() throws Exception {
        JasperReportService service = new JasperReportService(mock(ReportStorageService.class));

        for (String templateName : new String[] {"factura", "factura_electronica", "orden_servicio"}) {
            JasperReport report = service.getSystemTemplate(templateName);
            assertNotNull(report, templateName);
        }
    }

    @org.junit.jupiter.api.io.TempDir
    Path tempDir;

    @Test
    void compilesWhenRunningFromSpringBootExecutableJar() throws Exception {
        Path jasperJar = Path.of(JasperReport.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        Path ecjJar = Path.of(org.eclipse.jdt.internal.compiler.Compiler.class.getProtectionDomain()
                .getCodeSource().getLocation().toURI());
        Path executableJar = tempDir.resolve("inventory-backend.jar");
        try (JarOutputStream jar = new JarOutputStream(Files.newOutputStream(executableJar))) {
            addJarEntry(jar, "BOOT-INF/lib/jasperreports.jar", jasperJar);
            addJarEntry(jar, "BOOT-INF/lib/ecj.jar", ecjJar);
            jar.putNextEntry(new JarEntry("BOOT-INF/classes/"));
            jar.closeEntry();
        }

        String originalClasspath = System.getProperty("java.class.path");
        String originalCompilerClasspath = System.getProperty("net.sf.jasperreports.compiler.classpath");
        try {
            System.setProperty("java.class.path", executableJar.toString());
            System.clearProperty("net.sf.jasperreports.compiler.classpath");
            JasperReportService service = new JasperReportService(mock(ReportStorageService.class));
            try (InputStream jrxml = getClass().getResourceAsStream("/reports/orden_servicio.jrxml")) {
                assertNotNull(jrxml);
                assertNotNull(service.compileJrxml(jrxml.readAllBytes()));
            }
        } finally {
            System.setProperty("java.class.path", originalClasspath);
            if (originalCompilerClasspath == null) {
                System.clearProperty("net.sf.jasperreports.compiler.classpath");
            } else {
                System.setProperty("net.sf.jasperreports.compiler.classpath", originalCompilerClasspath);
            }
        }
    }

    private void addJarEntry(JarOutputStream targetJar, String entryName, Path sourceJar) throws Exception {
        targetJar.putNextEntry(new JarEntry(entryName));
        Files.copy(sourceJar, targetJar);
        targetJar.closeEntry();
    }

    @Test
    void generaPdfConServiciosYProductosSinLogo() throws Exception {
        JasperReportService service = new JasperReportService(mock(ReportStorageService.class));
        var items = List.of(
                new FacturacionElectronicaService.FacturaItem(BigDecimal.ONE, "S1", "Diagnóstico",
                        "Servicio", new BigDecimal("40.00"), BigDecimal.ZERO, new BigDecimal("40.00")),
                new FacturacionElectronicaService.FacturaItem(BigDecimal.ONE, "P1", "Repuesto",
                        "Bien", new BigDecimal("80.00"), BigDecimal.ZERO, new BigDecimal("80.00")));
        byte[] pdf = service.exportToPdf(service.getSystemTemplate("factura_electronica"),
                new java.util.HashMap<>(Map.of("TIPO_ORIGEN", "ORDEN_SERVICIO_CON_VENTA", "TOTAL_PAGAR", new BigDecimal("120.00"))),
                new JRBeanCollectionDataSource(items));

        assertTrue(pdf.length > 4);
        assertEquals("%PDF", new String(pdf, 0, 4, java.nio.charset.StandardCharsets.US_ASCII));
        PdfReader reader = new PdfReader(pdf);
        assertTrue(reader.getNumberOfPages() >= 1);
        String text = new PdfTextExtractor(reader).getTextFromPage(1);
        assertTrue(text.contains("DOCUMENTO INTERNO NO VALIDADO"));
        assertTrue(text.contains("Diagnóstico"));
        assertTrue(text.contains("Repuesto"));
        reader.close();
    }

    @Test
    void generaPdfDeMultiplesPaginas() throws Exception {
        JasperReportService service = new JasperReportService(mock(ReportStorageService.class));
        var item = new FacturacionElectronicaService.FacturaItem(BigDecimal.ONE, "S1", "Reparación técnica",
                "Servicio", new BigDecimal("40.00"), BigDecimal.ZERO, new BigDecimal("40.00"));
        byte[] pdf = service.exportToPdf(service.getSystemTemplate("factura_electronica"),
                new java.util.HashMap<>(Map.of("TIPO_ORIGEN", "ORDEN_SERVICIO_PURO")),
                new JRBeanCollectionDataSource(java.util.Collections.nCopies(80, item)));

        PdfReader reader = new PdfReader(pdf);
        assertTrue(reader.getNumberOfPages() > 1);
        assertTrue(new PdfTextExtractor(reader).getTextFromPage(1).contains("Reparación técnica"));
        reader.close();
    }
}
