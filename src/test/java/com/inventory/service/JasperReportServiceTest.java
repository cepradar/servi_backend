package com.inventory.service;

import net.sf.jasperreports.engine.JasperReport;
import net.sf.jasperreports.engine.data.JRBeanCollectionDataSource;
import net.sf.jasperreports.engine.data.JRMapCollectionDataSource;
import com.inventory.dto.VentaDto;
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

        for (String templateName : new String[] {"factura", "factura_electronica", "orden_servicio", "reporte_dashboard_admin"}) {
            JasperReport report = service.getSystemTemplate(templateName);
            assertNotNull(report, templateName);
        }
        assertNotNull(service.compileJrxml(Files.readAllBytes(
                Path.of("reports-storage/system_orden_servicio.jrxml"))));
    }

    @Test
    void generaPdfDelReporteAdministrativoConDatosDeDashboard() throws Exception {
        JasperReportService service = new JasperReportService(mock(ReportStorageService.class));
        Map<String, Object> parameters = new java.util.HashMap<>();
        parameters.put("REPORT_DATE", "2026-12-06");
        parameters.put("INVENTORY_VALUE", new BigDecimal("125000.00"));
        parameters.put("TOTAL_PRODUCTS", 12);
        parameters.put("SALES_THIS_MONTH", new BigDecimal("45000.00"));
        parameters.put("SALES_LAST_MONTH", new BigDecimal("39000.00"));
        parameters.put("PENDING_SERVICES", 4);
        parameters.put("ACTIVE_TECHNICIANS", 2);
        parameters.put("UNASSIGNED_SERVICES", 1);
        parameters.put("MIN_TECHNICIAN_LOAD", 1);
        parameters.put("MAX_TECHNICIAN_LOAD", 2);
        List<Map<String, ?>> rows = new java.util.ArrayList<>();
        rows.add(Map.of(
                "category", "Reposición",
                "item", "Filtro de agua",
                "quantity", 2,
                "metric", "Mínimo 5 | Faltan 3 | Vendidos 8",
            "recommendation", "Evaluar compra según brecha y rotación."));

        byte[] pdf = service.exportToPdf(service.getSystemTemplate("reporte_dashboard_admin"), parameters,
                new JRMapCollectionDataSource(rows));

        assertTrue(pdf.length > 4);
        assertEquals("%PDF", new String(pdf, 0, 4, java.nio.charset.StandardCharsets.US_ASCII));
        PdfReader reader = new PdfReader(pdf);
        String text = new PdfTextExtractor(reader).getTextFromPage(1);
        assertTrue(text.contains("Informe administrativo"));
        assertTrue(text.contains("Filtro de agua"));
        assertTrue(text.contains("Ventas este mes") || text.contains("VENTAS ESTE MES"));
        reader.close();

        try (InputStream jrxml = getClass().getResourceAsStream("/reports/reporte_dashboard_admin.jrxml")) {
            assertNotNull(jrxml);
            byte[] preview = service.generarPreview(jrxml.readAllBytes(), "INVENTARIO");
            assertEquals("%PDF", new String(preview, 0, 4, java.nio.charset.StandardCharsets.US_ASCII));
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
    void generaOrdenConTodasLasLineasDeServicio() throws Exception {
        JasperReportService service = new JasperReportService(mock(ReportStorageService.class));
        var primero = new com.inventory.dto.OrdenDeServicioDetalleDto();
        primero.setRegServicio(1);
        primero.setServicioCodigo("SRV-01");
        primero.setServicioNombre("Mantenimiento preventivo");
        primero.setCantidad(1);
        primero.setPrecioUnitario(new BigDecimal("25000.00"));
        primero.setSubtotal(new BigDecimal("25000.00"));
        primero.setObservaciones("Limpieza interna realizada");
        primero.setCierreTecnico("Equipo probado y operativo");
        List<Map<String, ?>> rows = new java.util.ArrayList<>(
            JasperReportService.crearFilasServiciosOrden(List.of(primero)));
        rows.add(JasperReportService.crearFilaOrden(2, "Producto", "P-01", "Filtro de carbón", 2,
            new BigDecimal("12000.00"), new BigDecimal("24000.00"), null, null));

        byte[] pdf = service.exportToPdf(service.getSystemTemplate("orden_servicio"),
            new java.util.HashMap<>(Map.of("EMPRESA_NOMBRE", "ServiPrada", "TOTAL_COSTO", "$ 49.000,00",
                "PARTES_CAMBIADAS", "Filtro de carbón")),
            new JRMapCollectionDataSource(rows));

        PdfReader reader = new PdfReader(pdf);
        String text = new PdfTextExtractor(reader).getTextFromPage(1);
        assertTrue(text.contains("Mantenimiento preventivo"));
        assertTrue(text.contains("Limpieza interna realizada"));
        assertTrue(text.contains("Equipo probado y operativo"));
        assertTrue(text.contains("Filtro de carbón"));
        assertTrue(!text.contains("Partes cambiadas:"));
        assertEquals(1, text.split("Filtro de carbón", -1).length - 1);
        assertTrue(text.contains("P-01"));
        assertTrue(text.contains("Producto"));
        assertTrue(text.contains("$ 49.000,00"));
        assertTrue(text.contains("$ 25.000,00"));
        assertTrue(text.contains("$ 24.000,00"));
        assertTrue(text.contains("TOTAL DE LA ORDEN"));
        assertTrue(!text.contains("Costo del servicio:"));
        assertEquals(1, text.split("TOTAL DE LA ORDEN", -1).length - 1);
        reader.close();

        com.inventory.dto.OrdenDeServicioDto orden = new com.inventory.dto.OrdenDeServicioDto();
        orden.setTotalCosto(new BigDecimal("25000.00"));
        VentaDto venta = new VentaDto();
        venta.setTotalVenta(new BigDecimal("24000.00"));
        assertEquals(new BigDecimal("49000.00"), DocumentoGeneradorService.calcularTotalOrdenConVentas(
            orden, List.of(venta)));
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
