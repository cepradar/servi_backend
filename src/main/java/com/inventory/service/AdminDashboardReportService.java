package com.inventory.service;

import com.inventory.model.ReportTemplate;
import com.inventory.repository.ReportTemplateRepository;
import net.sf.jasperreports.engine.JasperReport;
import net.sf.jasperreports.engine.data.JRMapCollectionDataSource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class AdminDashboardReportService {

    private final DashboardService dashboardService;
    private final ReportTemplateRepository templateRepository;
    private final ReportStorageService storageService;
    private final JasperReportService jasperService;

    public AdminDashboardReportService(DashboardService dashboardService,
                                       ReportTemplateRepository templateRepository,
                                       ReportStorageService storageService,
                                       JasperReportService jasperService) {
        this.dashboardService = dashboardService;
        this.templateRepository = templateRepository;
        this.storageService = storageService;
        this.jasperService = jasperService;
    }

    @Transactional(readOnly = true)
    public byte[] generarPdf() throws Exception {
        ReportTemplate template = templateRepository.findByCodigoAndActivoTrue("ADMIN_DASHBOARD")
                .orElseThrow(() -> new IllegalStateException("La plantilla del reporte administrativo no está activa"));
        if (template.getArchivoJrxmlNombre() == null) {
            throw new IllegalStateException("La plantilla administrativa no tiene un archivo JRXML asociado");
        }

        Map<String, Object> data = dashboardService.getAdminDashboardReportData();
        JasperReport report = jasperService.compileJrxml(storageService.readFile(template.getArchivoJrxmlNombre()));
        Map<String, Object> parameters = new HashMap<>();
        parameters.put("REPORT_DATE", LocalDate.now().toString());
        parameters.put("INVENTORY_VALUE", decimal(data.get("totalInventoryValue")));
        parameters.put("TOTAL_PRODUCTS", integer(data.get("totalProducts")));
        parameters.put("SALES_THIS_MONTH", decimal(data.get("salesThisMonth")));
        parameters.put("SALES_LAST_MONTH", decimal(data.get("salesLastMonth")));
        parameters.put("PENDING_SERVICES", integer(data.get("pendingServices")));
        parameters.put("ACTIVE_TECHNICIANS", integer(data.get("activeTechnicians")));
        parameters.put("UNASSIGNED_SERVICES", integer(data.get("unassignedServices")));
        parameters.put("MIN_TECHNICIAN_LOAD", integer(data.get("minTechnicianLoad")));
        parameters.put("MAX_TECHNICIAN_LOAD", integer(data.get("maxTechnicianLoad")));

        List<Map<String, ?>> rows = new ArrayList<>(buildRows(data));
        return jasperService.exportToPdf(report, parameters, new JRMapCollectionDataSource(rows));
    }

    private List<Map<String, Object>> buildRows(Map<String, Object> data) {
        List<Map<String, Object>> rows = new ArrayList<>();
        Map<String, Integer> salesByProduct = new HashMap<>();
        for (Map<String, Object> product : maps(data.get("topProducts"))) {
            salesByProduct.put(String.valueOf(product.get("productId")), integer(product.get("quantitySold")));
            rows.add(row("Más vendidos", text(product.get("name")), integer(product.get("quantitySold")),
                    "Unidades vendidas", "Usar como señal de rotación al planificar compras."));
        }

        for (Map<String, Object> product : maps(data.get("lowStock"))) {
            int current = integer(product.get("quantity"));
            int minimum = integer(product.get("stockMinimo"));
            int gap = Math.max(0, minimum - current);
            int sold = salesByProduct.getOrDefault(String.valueOf(product.get("id")), 0);
            rows.add(row("Reposición", text(product.get("name")), current,
                    "Mínimo " + minimum + " | Faltan " + gap + " | Vendidos " + sold,
                    gap == 0 ? "En el límite mínimo; revisar tendencia de ventas." : "Evaluar compra según brecha y rotación."));
        }

        for (Map<String, Object> technician : maps(data.get("technicianWorkloads"))) {
            String name = text(technician.get("name"));
            String username = text(technician.get("username"));
            rows.add(row("Carga técnica", name.isBlank() ? username : name + " (" + username + ")",
                    integer(technician.get("pendingServices")), "Órdenes abiertas asignadas",
                    "Considerar esta carga junto con complejidad y disponibilidad."));
        }

        rows.add(row("Asignación", "Órdenes sin técnico", integer(data.get("unassignedServices")),
                "Pendientes sin responsable", "Asignar considerando la carga actual del equipo."));
        return rows;
    }

    private Map<String, Object> row(String category, String item, int quantity, String metric, String recommendation) {
        return Map.of("category", category, "item", item, "quantity", quantity,
                "metric", metric, "recommendation", recommendation);
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> maps(Object value) {
        return value instanceof List<?> list ? (List<Map<String, Object>>) list : List.of();
    }

    private int integer(Object value) {
        return value instanceof Number number ? number.intValue() : 0;
    }

    private BigDecimal decimal(Object value) {
        if (value instanceof BigDecimal amount) return amount;
        return value instanceof Number number ? BigDecimal.valueOf(number.doubleValue()) : BigDecimal.ZERO;
    }

    private String text(Object value) {
        return value == null ? "" : value.toString();
    }
}