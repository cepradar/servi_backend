package com.inventory.service;

import com.inventory.dto.ProductDto;
import com.inventory.model.DashboardConfig;
import com.inventory.model.Product;
import com.inventory.model.VentaDetalle;
import com.inventory.repository.DashboardConfigRepository;
import com.inventory.repository.OrdenDeServicioRepository;
import com.inventory.repository.ProductRepository;
import com.inventory.repository.VentaDetalleRepository;
import com.inventory.repository.VentaRepository;
import com.inventory.repository.ServicioRepository;
import com.inventory.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class DashboardService {

    @Autowired private ProductRepository productRepository;
    @Autowired private VentaDetalleRepository ventaDetalleRepository;
    @Autowired private VentaRepository ventaRepository;
    @Autowired private OrdenDeServicioRepository ordenDeServicioRepository;
    @Autowired private ServicioRepository servicioRepository;
    @Autowired private DashboardConfigRepository dashboardConfigRepository;
    @Autowired private UserRepository userRepository;

    public Map<String, Object> getDashboardForRole(String role, String username) {
        if (role == null) role = "USER";
        Map<String,Object> result = new HashMap<>();
        if ("ADMIN".equalsIgnoreCase(role)) {
            result.put("admin", buildAdminDashboard());
        } else if ("TECNICO".equalsIgnoreCase(role) || "TECH".equalsIgnoreCase(role)) {
            result.put("tech", buildTechDashboard(username));
        } else {
            result.put("message", "No dashboard definido para el rol: " + role);
        }
        return result;
    }

    public Map<String,Object> getConfigForRole(String role) {
        Optional<DashboardConfig> cfg = dashboardConfigRepository.findById(role);
        if (cfg.isPresent()) {
            Map<String,Object> m = new HashMap<>();
            m.put("role", cfg.get().getRole());
            m.put("startScreen", cfg.get().getStartScreen());
            m.put("configJson", cfg.get().getConfigJson());
            return m;
        }
        return Map.of("role", role, "startScreen", "WELCOME");
    }

    public DashboardConfig saveConfig(DashboardConfig cfg) {
        return dashboardConfigRepository.save(cfg);
    }

    private Map<String,Object> buildAdminDashboard() {
        Map<String,Object> admin = new HashMap<>();

        List<Product> products = productRepository.findAll();
        int totalProducts = products.size();
        BigDecimal totalInventoryValue = products.stream()
                .map(p -> BigDecimal.valueOf(p.getPrice()).multiply(BigDecimal.valueOf(p.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        List<Map<String,Object>> lowStock = products.stream()
            .filter(p -> p.getQuantity() <= p.getStockMinimo())
            .map(p -> {
                Map<String,Object> m = new HashMap<>();
                m.put("id", p.getId());
                m.put("name", p.getName());
                m.put("quantity", p.getQuantity());
                m.put("stockMinimo", p.getStockMinimo());
                return m;
            })
            .collect(Collectors.toList());

        // Top products by quantity sold (use DB aggregation)
        List<Object[]> topRaw = ventaDetalleRepository.findTopProductsNative(10);
        List<String> topIds = topRaw.stream().map(r -> r[0] != null ? r[0].toString() : null).filter(Objects::nonNull).collect(Collectors.toList());
        Map<String, String> namesById = new HashMap<>();
        if (!topIds.isEmpty()) {
            productRepository.findAllById(topIds).forEach(p -> namesById.put(p.getId(), p.getName()));
        }
        List<Map<String,Object>> topProducts = topRaw.stream().map(r -> {
            String id = r[0] != null ? r[0].toString() : null;
            Number qty = r[1] instanceof Number ? (Number) r[1] : null;
            Map<String,Object> m = new HashMap<>();
            m.put("productId", id);
            m.put("name", id != null ? namesById.getOrDefault(id, "(sin nombre)") : "(sin id)");
            m.put("quantitySold", qty != null ? qty.intValue() : 0);
            return m;
        }).collect(Collectors.toList());

        // Sales stats: this month and last month
        YearMonth now = YearMonth.now();
        LocalDateTime startThis = now.atDay(1).atStartOfDay();
        LocalDateTime endThis = now.atEndOfMonth().atTime(23,59,59);
        YearMonth last = now.minusMonths(1);
        LocalDateTime startLast = last.atDay(1).atStartOfDay();
        LocalDateTime endLast = last.atEndOfMonth().atTime(23,59,59);

        // Sales totals (kept via repository methods)
        var ventasThis = ventaRepository.findVentasByFechaRango(startThis, endThis);
        var ventasLast = ventaRepository.findVentasByFechaRango(startLast, endLast);
        BigDecimal totalThis = ventasThis.stream().map(v -> v.getTotalVenta() != null ? v.getTotalVenta() : BigDecimal.ZERO)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalLast = ventasLast.stream().map(v -> v.getTotalVenta() != null ? v.getTotalVenta() : BigDecimal.ZERO)
            .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Sales trend (per day) — use native aggregation
        List<Object[]> trendRaw = ventaRepository.findSalesSumByDayNative(startThis.minusDays(30), endThis);
        List<Map<String,Object>> salesTrend = trendRaw.stream().map(r -> {
            Map<String,Object> m = new HashMap<>();
            m.put("day", r[0]);
            m.put("total", r[1]);
            return m;
        }).collect(Collectors.toList());
        admin.put("salesTrend", salesTrend);

        admin.put("totalInventoryValue", totalInventoryValue);
        admin.put("totalProducts", totalProducts);
        admin.put("lowStock", lowStock);
        admin.put("topProducts", topProducts);
        admin.put("salesThisMonth", totalThis);
        admin.put("salesLastMonth", totalLast);

        // Services statistics (counts)
        long totalServices = servicioRepository.count();
        long pendingServices = ordenDeServicioRepository.findServiciosPendientes().size();
        admin.put("totalServices", totalServices);
        admin.put("pendingServices", pendingServices);

        return admin;
    }

        public Map<String, Object> getAdminDashboardReportData() {
        Map<String, Object> reportData = buildAdminDashboard();
        List<com.inventory.model.OrdenDeServicio> pendingOrders = ordenDeServicioRepository.findServiciosPendientes();
        List<com.inventory.model.User> technicians = userRepository.findActiveByRoleNames(List.of("TECNICO", "TECH"));
        Map<String, Long> assignmentsByUsername = pendingOrders.stream()
            .filter(order -> order.getTecnicoAsignado() != null)
            .collect(Collectors.groupingBy(order -> order.getTecnicoAsignado().getUsername(), Collectors.counting()));

        List<Map<String, Object>> technicianWorkloads = technicians.stream()
            .map(technician -> {
                Map<String, Object> workload = new HashMap<>();
                workload.put("username", technician.getUsername());
                workload.put("name", ((technician.getFirstName() != null ? technician.getFirstName() : "") + " "
                    + (technician.getLastName() != null ? technician.getLastName() : "")).trim());
                workload.put("pendingServices", assignmentsByUsername.getOrDefault(technician.getUsername(), 0L));
                return workload;
            })
            .sorted(Comparator.comparingLong(item -> ((Number) item.get("pendingServices")).longValue()))
            .collect(Collectors.toList());
        int minimumLoad = technicianWorkloads.stream()
            .mapToInt(item -> ((Number) item.get("pendingServices")).intValue()).min().orElse(0);
        int maximumLoad = technicianWorkloads.stream()
            .mapToInt(item -> ((Number) item.get("pendingServices")).intValue()).max().orElse(0);
        long unassignedServices = pendingOrders.stream().filter(order -> order.getTecnicoAsignado() == null).count();

        reportData.put("technicianWorkloads", technicianWorkloads);
        reportData.put("activeTechnicians", technicians.size());
        reportData.put("unassignedServices", unassignedServices);
        reportData.put("minTechnicianLoad", minimumLoad);
        reportData.put("maxTechnicianLoad", maximumLoad);
        return reportData;
        }

    private Map<String,Object> toTechServiceMap(com.inventory.model.OrdenDeServicio s) {
        Map<String,Object> m = new HashMap<>();
        var c = s.getCliente();
        var eq = s.getClienteElectrodomestico();
        m.put("id", s.getId());
        m.put("cliente", c != null ? ((c.getNombre() != null ? c.getNombre() : "") + " " + (c.getApellido() != null ? c.getApellido() : "")).trim() : "");
        m.put("telefono", c != null ? c.getTelefono() : null);
        String equipo = "";
        if (eq != null) {
            equipo = String.join(" ",
                eq.getElectrodomesticoTipo() != null ? eq.getElectrodomesticoTipo() : "",
                eq.getMarcaElectrodomestico() != null && eq.getMarcaElectrodomestico().getNombre() != null ? eq.getMarcaElectrodomestico().getNombre() : "",
                eq.getElectrodomesticoModelo() != null ? eq.getElectrodomesticoModelo() : "").trim().replaceAll("\\s+", " ");
        }
        m.put("equipo", equipo);
        m.put("falla", s.getDescripcionProblema());
        m.put("fechaIngreso", s.getFechaIngreso());
        m.put("estado", s.getEstado() != null ? s.getEstado().getNombre() : "");
        return m;
    }

    private Map<String,Object> buildTechDashboard(String username) {
        Map<String,Object> tech = new HashMap<>();
        // Services assigned to technician and pending
        var assigned = ordenDeServicioRepository.findByTecnicoAsignadoUsername(username);
        var pendientes = ordenDeServicioRepository.findServiciosPendientes();

        var entregadas = ordenDeServicioRepository.findEntregadasByTecnicoUsername(username);

        tech.put("assignedServices", assigned.stream().map(this::toTechServiceMap).collect(Collectors.toList()));
        tech.put("completedServices", entregadas.stream().map(this::toTechServiceMap).collect(Collectors.toList()));
        tech.put("pendingServices", pendientes.stream().map(this::toTechServiceMap).collect(Collectors.toList()));

        // Earnings and counts: services last month / this month
        YearMonth now = YearMonth.now();
        LocalDateTime startThis = now.atDay(1).atStartOfDay();
        LocalDateTime endThis = now.atEndOfMonth().atTime(23,59,59);
        YearMonth last = now.minusMonths(1);
        LocalDateTime startLast = last.atDay(1).atStartOfDay();
        LocalDateTime endLast = last.atEndOfMonth().atTime(23,59,59);

        var serviciosThis = ordenDeServicioRepository.findByFechaIngresoRango(startThis, endThis);
        var serviciosLast = ordenDeServicioRepository.findByFechaIngresoRango(startLast, endLast);

        tech.put("servicesThisMonthCount", serviciosThis.size());
        tech.put("servicesLastMonthCount", serviciosLast.size());

        // Earnings: sum ventas linked to orders assigned to this technician using DB aggregation
        java.math.BigDecimal earningsThis = ventaRepository.sumVentasByTecnicoAndDateRange(username, startThis, endThis);
        java.math.BigDecimal earningsLast = ventaRepository.sumVentasByTecnicoAndDateRange(username, startLast, endLast);
        tech.put("earningsThisMonth", earningsThis != null ? earningsThis : BigDecimal.ZERO);
        tech.put("earningsLastMonth", earningsLast != null ? earningsLast : BigDecimal.ZERO);

        return tech;
    }
}
