package com.inventory.integration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@EnabledIfEnvironmentVariable(named = "RBAC_HTTP_INTEGRATION", matches = "true")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class RbacHttpIntegrationTest {

    @Autowired TestRestTemplate http;
    @Autowired JdbcTemplate jdbc;
    private String adminToken;
    private String technicianToken;

    @DynamicPropertySource
    static void requireIsolatedDatabase(DynamicPropertyRegistry registry) {
        String url = System.getenv("DB_URL");
        if (url == null || !url.matches("jdbc:postgresql://localhost:5432/serviprueba_rbac_[a-z0-9]+")) {
            throw new IllegalStateException("Las pruebas HTTP RBAC requieren una base PostgreSQL aislada serviprueba_rbac_*.");
        }
        registry.add("spring.datasource.url", () -> url);
    }

    @BeforeEach
    void authenticate() {
        adminToken = login("ADMIN", "APP_BOOTSTRAP_ADMIN_PASSWORD");
        technicianToken = login("TECNICO", "APP_BOOTSTRAP_TECHNICIAN_PASSWORD");
    }

    private String login(String username, String passwordVariable) {
        String password = System.getenv(passwordVariable);
        assertNotNull(password, passwordVariable + " debe configurarse para la prueba aislada.");
        ResponseEntity<Map> response = http.postForEntity("/auth/login",
                Map.of("username", username, "password", password), Map.class);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        Object token = response.getBody().get("token");
        assertNotNull(token);
        return token.toString();
    }

    private ResponseEntity<String> request(HttpMethod method, String path, String token, Object body) {
        HttpHeaders headers = new HttpHeaders();
        if (token != null) headers.setBearerAuth(token);
        return http.exchange(path, method, new HttpEntity<>(body, headers), String.class);
    }

    @Test
    void protegeEndpointsYAplicacionesAdministrativas() {
        assertEquals(HttpStatus.UNAUTHORIZED, request(HttpMethod.GET, "/api/ventas/listar", null, null).getStatusCode());
        assertEquals(HttpStatus.UNAUTHORIZED, request(HttpMethod.GET, "/api/ventas/listar", "invalid.token.value", null).getStatusCode());
        assertEquals(HttpStatus.OK, request(HttpMethod.GET, "/api/roles", adminToken, null).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, request(HttpMethod.GET, "/api/roles", technicianToken, null).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, request(HttpMethod.POST, "/api/ventas/no-existe/anular", technicianToken, Map.of()).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, request(HttpMethod.POST, "/api/servicios-reparacion/no-existe/anular", technicianToken, Map.of()).getStatusCode());
        assertEquals(HttpStatus.FORBIDDEN, request(HttpMethod.POST, "/api/servicios-reparacion/no-existe/asignar-tecnico",
                technicianToken, Map.of("tecnicoUsername", "TECNICO")).getStatusCode());
        assertEquals(HttpStatus.OK, request(HttpMethod.GET, "/api/servicios-reparacion/listar", technicianToken, null).getStatusCode());
    }

    @Test
    void revocarPermisoInvalidaAutoridadAunqueElJwtNoCambie() {
        assertEquals(HttpStatus.OK, request(HttpMethod.GET, "/api/ventas/listar", technicianToken, null).getStatusCode());
        try {
            assertEquals(HttpStatus.OK, request(HttpMethod.PUT, "/api/permissions/role/TECNICO", adminToken,
                    List.of(Map.of("permissionCode", "sales.read", "active", false, "reason", "prueba aislada"))).getStatusCode());
            assertEquals(HttpStatus.FORBIDDEN, request(HttpMethod.GET, "/api/ventas/listar", technicianToken, null).getStatusCode());
        } finally {
            assertEquals(HttpStatus.OK, request(HttpMethod.PUT, "/api/permissions/role/TECNICO", adminToken,
                    List.of(Map.of("permissionCode", "sales.read", "active", true, "reason", "restaurar prueba aislada"))).getStatusCode());
        }
        assertEquals(HttpStatus.OK, request(HttpMethod.GET, "/api/ventas/listar", technicianToken, null).getStatusCode());
    }

    @Test
    void ventasAjenasYCheckoutNoSePuedenPagarSinAutorizacion() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String own = "RBT-" + suffix;
        String other = "RBA-" + suffix;
        String online = "RBO-" + suffix;
        try {
            jdbc.update("INSERT INTO venta (id, activo, descuento, estado, fecha, usuario_username, checkout_key) VALUES (?, true, 0, 'ABIERTA', now(), ?, ?)",
                    own, "TECNICO", null);
            jdbc.update("INSERT INTO venta (id, activo, descuento, estado, fecha, usuario_username, checkout_key) VALUES (?, true, 0, 'ABIERTA', now(), ?, ?)",
                    other, "ADMIN", null);
            jdbc.update("INSERT INTO venta (id, activo, descuento, estado, fecha, usuario_username, checkout_key) VALUES (?, true, 0, 'ABIERTA', now(), ?, ?)",
                    online, "ADMIN", UUID.randomUUID().toString());

            var tecnicoList = request(HttpMethod.GET, "/api/ventas/listar", technicianToken, null);
            assertEquals(HttpStatus.OK, tecnicoList.getStatusCode());
            assertTrue(tecnicoList.getBody().contains(own));
            assertTrue(tecnicoList.getBody().contains(other));
            assertEquals(HttpStatus.FORBIDDEN, request(HttpMethod.GET, "/api/ventas/" + other, technicianToken, null).getStatusCode());
            assertEquals(HttpStatus.FORBIDDEN, request(HttpMethod.POST, "/api/ventas/" + other + "/pagar", technicianToken, Map.of("formaPago", "EFECTIVO")).getStatusCode());
            assertEquals(HttpStatus.CONFLICT, request(HttpMethod.POST, "/api/ventas/" + online + "/pagar", adminToken, Map.of("formaPago", "EFECTIVO")).getStatusCode());
            assertEquals(HttpStatus.OK, request(HttpMethod.POST, "/api/ventas/" + own + "/pagar", technicianToken, Map.of("formaPago", "EFECTIVO")).getStatusCode());
            assertEquals("PAGADA", jdbc.queryForObject("SELECT estado FROM venta WHERE id = ?", String.class, own));
            assertEquals("ABIERTA", jdbc.queryForObject("SELECT estado FROM venta WHERE id = ?", String.class, other));
            assertEquals("ABIERTA", jdbc.queryForObject("SELECT estado FROM venta WHERE id = ?", String.class, online));
        } finally {
            jdbc.update("DELETE FROM venta WHERE id IN (?, ?, ?)", own, other, online);
        }
    }

    @Test
    void tecnicoSoloAccedeYPagaOrdenesAsignadas() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String ownOrder = "RBT-O-" + suffix;
        String otherOrder = "RBA-O-" + suffix;
        String ownSale = "RBT-V-" + suffix;
        String otherSale = "RBA-V-" + suffix;
        Long clientId = null;
        Long applianceId = null;
        try {
            String category = jdbc.queryForObject("SELECT id FROM category_client ORDER BY id LIMIT 1", String.class);
            String documentType = jdbc.queryForObject("SELECT id FROM documento_tipo ORDER BY id LIMIT 1", String.class);
            clientId = jdbc.queryForObject(
                    "INSERT INTO clientes (nombre, apellido, nit, tipo_cliente, tipo_documento) VALUES (?, ?, ?, ?, ?) RETURNING id",
                    Long.class, "RBAC", "Prueba", "RBAC" + suffix, category, documentType);
            applianceId = jdbc.queryForObject(
                    "INSERT INTO cliente_electrodomesticos (estado, fecha_registro, numero_serie, cliente_id) VALUES ('ACTIVO', now(), ?, ?) RETURNING id",
                    Long.class, "RBAC" + suffix, clientId);
            for (String id : List.of(ownOrder, otherOrder)) {
                String technician = id.equals(ownOrder) ? "TECNICO" : "ADMIN";
                jdbc.update("INSERT INTO orden_de_servicio (id, activo, descripcion_problema, entregado, fecha_ingreso, prioridad, tipo_servicio, cliente_id, cliente_electrodomestico_id, estado, usuario_username, tecnico_asignado_username) VALUES (?, true, 'prueba RBAC', false, now(), 'MEDIA', 'REPARACION', ?, ?, 'SOC', 'ADMIN', ?)",
                        id, clientId, applianceId, technician);
            }
            jdbc.update("INSERT INTO venta (id, activo, descuento, estado, fecha, usuario_username, orden_de_servicio_id) VALUES (?, true, 0, 'ABIERTA', now(), 'ADMIN', ?)",
                    ownSale, ownOrder);
            jdbc.update("INSERT INTO venta (id, activo, descuento, estado, fecha, usuario_username, orden_de_servicio_id) VALUES (?, true, 0, 'ABIERTA', now(), 'ADMIN', ?)",
                    otherSale, otherOrder);

            assertEquals(HttpStatus.OK, request(HttpMethod.GET, "/api/servicios-reparacion/" + ownOrder, technicianToken, null).getStatusCode());
            assertEquals(HttpStatus.FORBIDDEN, request(HttpMethod.GET, "/api/servicios-reparacion/" + otherOrder, technicianToken, null).getStatusCode());
            var technicianOrders = request(HttpMethod.GET, "/api/servicios-reparacion/listar", technicianToken, null);
            assertEquals(HttpStatus.OK, technicianOrders.getStatusCode());
            assertTrue(technicianOrders.getBody().contains(ownOrder));
            assertTrue(technicianOrders.getBody().contains(otherOrder));
            assertEquals(HttpStatus.OK, request(HttpMethod.GET, "/api/servicios-reparacion/" + otherOrder, adminToken, null).getStatusCode());
            assertEquals(HttpStatus.FORBIDDEN, request(HttpMethod.POST, "/api/ventas/" + otherSale + "/pagar", technicianToken, Map.of("formaPago", "TRANSFERENCIA")).getStatusCode());
            assertEquals(HttpStatus.OK, request(HttpMethod.POST, "/api/ventas/" + ownSale + "/pagar", technicianToken, Map.of("formaPago", "TRANSFERENCIA")).getStatusCode());
            assertEquals("PAGADA", jdbc.queryForObject("SELECT estado FROM venta WHERE id = ?", String.class, ownSale));
            assertEquals("ABIERTA", jdbc.queryForObject("SELECT estado FROM venta WHERE id = ?", String.class, otherSale));
        } finally {
            jdbc.update("DELETE FROM venta WHERE id IN (?, ?)", ownSale, otherSale);
            jdbc.update("DELETE FROM orden_de_servicio WHERE id IN (?, ?)", ownOrder, otherOrder);
            if (applianceId != null) jdbc.update("DELETE FROM cliente_electrodomesticos WHERE id = ?", applianceId);
            if (clientId != null) jdbc.update("DELETE FROM clientes WHERE id = ?", clientId);
        }
    }
}
