package com.inventory.integration;

import com.inventory.dto.FacturacionConfigRequest;
import com.inventory.model.Venta;
import com.inventory.model.VentaDetalle;
import com.inventory.repository.ClienteRepository;
import com.inventory.repository.FacturaDetalleOrigenRepository;
import com.inventory.repository.ProductRepository;
import com.inventory.repository.UserRepository;
import com.inventory.repository.VentaRepository;
import com.inventory.service.FacturacionConfigService;
import com.inventory.service.FacturacionElectronicaService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@EnabledIfEnvironmentVariable(named = "BILLING_DB_INTEGRATION", matches = "true")
@SpringBootTest
@ActiveProfiles("local")
class FacturacionConcurrenciaIntegrationTest {

    @Autowired FacturacionConfigService service;
    @Autowired PlatformTransactionManager transactionManager;
    @Autowired FacturacionElectronicaService facturacion;
    @Autowired VentaRepository ventas;
    @Autowired ProductRepository productos;
    @Autowired ClienteRepository clientes;
    @Autowired UserRepository usuarios;
    @Autowired FacturaDetalleOrigenRepository origenes;

    @DynamicPropertySource
    static void requireIsolatedDatabase(DynamicPropertyRegistry registry) {
        String url = System.getenv("DB_URL");
        if (!"jdbc:postgresql://127.0.0.1:55439/serviprada_facturacion_test".equals(url)) {
            throw new IllegalStateException("La prueba requiere la base PostgreSQL aislada de facturación.");
        }
        registry.add("spring.datasource.url", () -> url);
    }

    @Test
    void solicitudesSimultaneasReservanNumerosDistintos() throws Exception {
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        transaction.executeWithoutResult(status -> service.actualizar(new FacturacionConfigRequest(true, "TCON", 0L), "test"));
        long consecutivoOficialAntes = service.obtener().ultimoConsecutivo();
        CountDownLatch start = new CountDownLatch(1);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var first = executor.submit(() -> {
                start.await();
                return transaction.execute(status -> service.reservarSiguienteDian("SP").numero().numero());
            });
            var second = executor.submit(() -> {
                start.await();
                return transaction.execute(status -> service.reservarSiguienteDian("SP").numero().numero());
            });
            start.countDown();
            assertNotEquals(first.get(30, TimeUnit.SECONDS), second.get(30, TimeUnit.SECONDS));
            assertEquals(consecutivoOficialAntes, service.obtener().ultimoConsecutivo());
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void transaccionFallidaNoConsumeElConsecutivo() {
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        transaction.executeWithoutResult(status -> service.actualizar(new FacturacionConfigRequest(true, "TROLL", 0L), "test"));
        java.util.concurrent.atomic.AtomicLong numeroRevertido = new java.util.concurrent.atomic.AtomicLong();
        assertThrows(IllegalStateException.class, () -> transaction.executeWithoutResult(status -> {
            numeroRevertido.set(service.reservarSiguienteDian("SP").numero().numero());
            throw new IllegalStateException("rollback de prueba");
        }));
        Long numero = transaction.execute(status -> service.reservarSiguienteDian("SP").numero().numero());
        assertEquals(numeroRevertido.get(), numero);
    }

    @Test
    void solicitudesSimultaneasParaUnaVentaDevuelvenUnaSolaFactura() throws Exception {
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        String ventaId = "TC-" + UUID.randomUUID().toString().substring(0, 8);
        transaction.executeWithoutResult(status -> {
            Venta venta = new Venta();
            venta.setId(ventaId);
            venta.setCliente(clientes.findAll().get(0));
            venta.setUsuario(usuarios.findById("ONLINE").orElseThrow());
            venta.setFecha(LocalDateTime.now());
            venta.setEstado("PAGADA");
            venta.setDetalles(List.of(new VentaDetalle(venta, productos.findById("PROD-PRUEBA-001").orElseThrow(),
                    1, new BigDecimal("10.00"))));
            ventas.saveAndFlush(venta);
        });
        CountDownLatch start = new CountDownLatch(1);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var first = executor.submit(() -> {
                start.await();
                return transaction.execute(status -> facturacion.emitirParaVentaDirecta(ventaId).orElseThrow().getId());
            });
            var second = executor.submit(() -> {
                start.await();
                return transaction.execute(status -> facturacion.emitirParaVentaDirecta(ventaId).orElseThrow().getId());
            });
            start.countDown();
            Long facturaId = first.get(30, TimeUnit.SECONDS);
            assertEquals(facturaId, second.get(30, TimeUnit.SECONDS));
            assertEquals(1, origenes.findByFacturaId(facturaId).size());
        } finally {
            executor.shutdownNow();
        }
    }
}