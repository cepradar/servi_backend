package com.inventory.service;

import com.inventory.config.NequiProperties;
import com.inventory.dto.NequiPaymentRequest;
import com.inventory.dto.NequiPaymentStatusDto;
import com.inventory.exception.NequiPaymentException;
import com.inventory.model.PagoTransaccion;
import com.inventory.model.PagoTransaccion.Estado;
import com.inventory.model.User;
import com.inventory.model.Venta;
import com.inventory.payment.nequi.*;
import com.inventory.repository.PagoTransaccionRepository;
import com.inventory.repository.VentaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/** Usa un gateway simulado: no prueba el contrato real de Nequi ni la concurrencia real de la base. */
class NequiPaymentServiceTest {

    private static final String KEY = "890d2fb2-4979-41e2-a97a-47e3af28d605";

    private NequiGateway gateway;
    private PagoTransaccionRepository payments;
    private VentaRepository ventas;
    private VentasService ventasService;
    private OrdenDeServicioService ordenDeServicioService;
    private NequiPaymentService service;
    private Venta sale;
    private final AtomicReference<PagoTransaccion> stored = new AtomicReference<>();

    @BeforeEach
    void setUp() {
        gateway = mock(NequiGateway.class);
        payments = mock(PagoTransaccionRepository.class);
        ventas = mock(VentaRepository.class);
        ventasService = mock(VentasService.class);
        ordenDeServicioService = mock(OrdenDeServicioService.class);
        NequiProperties properties = mock(NequiProperties.class);
        when(properties.getPaymentExpiryMinutes()).thenReturn(45);
        when(properties.getStuckCreationSeconds()).thenReturn(60);
        when(properties.getMinStatusCheckIntervalSeconds()).thenReturn(0);
        PlatformTransactionManager tm = mock(PlatformTransactionManager.class);
        when(tm.getTransaction(any())).thenReturn(new SimpleTransactionStatus());

        User owner = new User();
        owner.setUsername("cliente1");
        sale = spy(new Venta());
        sale.setId("ONLINE-V-000001");
        sale.setUsuario(owner);
        sale.setEstado("ABIERTA");
        sale.setActivo(true);
        sale.setCheckoutKey("checkout-key");
        doReturn(new BigDecimal("50000.00")).when(sale).getTotalVenta();

        when(ventas.findByIdForUpdate("ONLINE-V-000001")).thenReturn(Optional.of(sale));
        when(ventas.findById("ONLINE-V-000001")).thenReturn(Optional.of(sale));
        when(payments.findByClaveIdempotencia(anyString())).thenAnswer(i -> Optional.ofNullable(stored.get()));
        when(payments.findFirstByVenta_IdOrderByIdDesc(anyString())).thenAnswer(i -> Optional.ofNullable(stored.get()));
        when(payments.saveAndFlush(any())).thenAnswer(i -> persist(i.getArgument(0)));
        when(payments.save(any())).thenAnswer(i -> persist(i.getArgument(0)));
        when(payments.findById(1L)).thenAnswer(i -> Optional.ofNullable(stored.get()));
        when(payments.findByIdForUpdate(1L)).thenAnswer(i -> Optional.ofNullable(stored.get()));

        service = new NequiPaymentService(
                gateway, properties, payments, ventas, ventasService, ordenDeServicioService, tm);
    }

    private PagoTransaccion persist(PagoTransaccion payment) {
        ReflectionTestUtils.setField(payment, "id", 1L);
        stored.set(payment);
        return payment;
    }

    private NequiPaymentRequest request(String phone) {
        NequiPaymentRequest request = new NequiPaymentRequest();
        request.setPhoneNumber(phone);
        request.setIdempotencyKey(KEY);
        return request;
    }

    @Test
    void createsPendingPaymentUsingServerAmountAndKeepsOnlyLastFourDigits() {
        when(gateway.createPayment(any())).thenReturn(new NequiCreatePaymentResult("EXT-1"));

        NequiPaymentStatusDto dto = service.initiate("cliente1", "ONLINE-V-000001", request("3001234567"));

        assertEquals("PENDING", dto.getStatus());
        ArgumentCaptor<NequiCreatePaymentCommand> command = ArgumentCaptor.forClass(NequiCreatePaymentCommand.class);
        verify(gateway).createPayment(command.capture());
        assertEquals(0, new BigDecimal("50000").compareTo(command.getValue().amount()));
        assertEquals("4567", stored.get().getTelefonoUltimos4());
        assertEquals("EXT-1", stored.get().getReferenciaExterna());
    }

    @Test
    void sameIdempotencyKeyDoesNotChargeTwice() {
        when(gateway.createPayment(any())).thenReturn(new NequiCreatePaymentResult("EXT-1"));
        service.initiate("cliente1", "ONLINE-V-000001", request("3001234567"));
        service.initiate("cliente1", "ONLINE-V-000001", request("3001234567"));

        verify(gateway, times(1)).createPayment(any());
    }

    @Test
    void otherUsersSaleIsNotFound() {
        NequiPaymentException e = assertThrows(NequiPaymentException.class,
                () -> service.initiate("intruso", "ONLINE-V-000001", request("3001234567")));
        assertEquals(HttpStatus.NOT_FOUND, e.getStatus());
        verifyNoInteractions(gateway);
    }

    @Test
    void timeoutLeavesPaymentUncertainAndNotRetryable() {
        when(gateway.createPayment(any())).thenThrow(new NequiUncertainException("TIMEOUT", "timeout", null));

        NequiPaymentStatusDto dto = service.initiate("cliente1", "ONLINE-V-000001", request("3001234567"));

        assertEquals(Estado.UNCERTAIN, stored.get().getEstado());
        assertFalse(dto.isCanRetry());
    }

    @Test
    void missingContractReturns503AndMarksFailed() {
        when(gateway.createPayment(any())).thenThrow(new NequiNotAvailableException("NEQUI_CONTRACT_NOT_IMPLEMENTED", "x"));

        NequiPaymentException e = assertThrows(NequiPaymentException.class,
                () -> service.initiate("cliente1", "ONLINE-V-000001", request("3001234567")));

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, e.getStatus());
        assertEquals(Estado.FAILED, stored.get().getEstado());
    }

    @Test
    void approvedStatusSettlesSaleWithoutInvoicing() {
        when(gateway.createPayment(any())).thenReturn(new NequiCreatePaymentResult("EXT-1"));
        service.initiate("cliente1", "ONLINE-V-000001", request("3001234567"));
        when(gateway.getStatus(anyString(), anyString())).thenReturn(
                new NequiStatusResult(NequiPaymentStatus.APPROVED, "EXT-1", new BigDecimal("50000.00"), "COP"));

        NequiPaymentStatusDto dto = service.getStatus("cliente1", "ONLINE-V-000001");

        assertEquals("APPROVED", dto.getStatus());
        verify(ventasService).confirmarPagoCheckoutAprobado("ONLINE-V-000001");
        verify(ventasService, never()).facturarVentaPorOrden(anyString(), anyString());
    }

    @Test
    void orderPaymentSettlesServicesOnlyAfterApproval() {
        com.inventory.model.OrdenDeServicio order = new com.inventory.model.OrdenDeServicio();
        order.setId("O-NEQUI-1");
        order.setActivo(true);
        when(ordenDeServicioService.prepararPagoNequiOrden("O-NEQUI-1", "tec1", false)).thenReturn(order);
        when(ordenDeServicioService.calcularMontoPendientePago("O-NEQUI-1"))
                .thenReturn(new BigDecimal("75000.00"));
        when(payments.findFirstByOrdenDeServicio_IdOrderByIdDesc("O-NEQUI-1"))
                .thenAnswer(invocation -> Optional.ofNullable(stored.get()));
        when(gateway.createPayment(any())).thenReturn(new NequiCreatePaymentResult("EXT-ORDER-1"));

        NequiPaymentStatusDto started = service.initiateOrder("tec1", false, "O-NEQUI-1", request("3001234567"));
        assertEquals("PENDING", started.getStatus());
        when(gateway.getStatus(anyString(), anyString())).thenReturn(
                new NequiStatusResult(NequiPaymentStatus.APPROVED, "EXT-ORDER-1",
                        new BigDecimal("75000.00"), "COP"));

        NequiPaymentStatusDto approved = service.getOrderStatus("tec1", false, "O-NEQUI-1");

        assertEquals("APPROVED", approved.getStatus());
        verify(ordenDeServicioService).confirmarPagoNequiOrden("O-NEQUI-1");
        verify(ventasService, never()).confirmarPagoCheckoutAprobado(anyString());
    }

    @Test
    void amountMismatchNeverApproves() {
        when(gateway.createPayment(any())).thenReturn(new NequiCreatePaymentResult("EXT-1"));
        service.initiate("cliente1", "ONLINE-V-000001", request("3001234567"));
        when(gateway.getStatus(anyString(), anyString())).thenReturn(
                new NequiStatusResult(NequiPaymentStatus.APPROVED, "EXT-1", new BigDecimal("1.00"), "COP"));

        service.getStatus("cliente1", "ONLINE-V-000001");

        assertNotEquals(Estado.APPROVED, stored.get().getEstado());
        assertTrue(stored.get().isRequiereRevision());
        verify(ventasService, never()).confirmarPagoCheckoutAprobado(anyString());
    }

    @Test
    void rejectedAndExpiredAreFinalAndAllowRetry() {
        when(gateway.createPayment(any())).thenReturn(new NequiCreatePaymentResult("EXT-1"));
        service.initiate("cliente1", "ONLINE-V-000001", request("3001234567"));
        when(gateway.getStatus(anyString(), anyString())).thenReturn(
                new NequiStatusResult(NequiPaymentStatus.REJECTED, "EXT-1", new BigDecimal("50000.00"), "COP"));

        NequiPaymentStatusDto dto = service.getStatus("cliente1", "ONLINE-V-000001");

        assertEquals("REJECTED", dto.getStatus());
        assertTrue(dto.isCanRetry());
        verify(ventasService, never()).confirmarPagoCheckoutAprobado(anyString());
    }

    @Test
    void unknownProviderStatusIsNeverTreatedAsRejection() {
        when(gateway.createPayment(any())).thenReturn(new NequiCreatePaymentResult("EXT-1"));
        service.initiate("cliente1", "ONLINE-V-000001", request("3001234567"));
        when(gateway.getStatus(anyString(), anyString())).thenReturn(
                new NequiStatusResult(NequiPaymentStatus.UNKNOWN, "EXT-1", null, null));

        service.getStatus("cliente1", "ONLINE-V-000001");

        assertEquals(Estado.PENDING, stored.get().getEstado());
    }

    @Test
    void webhookConfirmsWithStatusQueryInsteadOfTrustingPayload() {
        when(gateway.createPayment(any())).thenReturn(new NequiCreatePaymentResult("EXT-1"));
        service.initiate("cliente1", "ONLINE-V-000001", request("3001234567"));
        String merchantRef = stored.get().getReferenciaComercio();
        when(gateway.parseWebhook(anyString(), any())).thenReturn(new NequiWebhookNotification(merchantRef));
        when(payments.findByProveedorAndReferenciaComercio("NEQUI", merchantRef)).thenReturn(Optional.of(stored.get()));
        when(gateway.getStatus(anyString(), anyString())).thenReturn(
                new NequiStatusResult(NequiPaymentStatus.APPROVED, "EXT-1", new BigDecimal("50000.00"), "COP"));

        service.handleWebhook("{}", Map.of());
        service.handleWebhook("{}", Map.of());

        verify(gateway, times(1)).getStatus(anyString(), anyString());
        verify(ventasService, times(2)).confirmarPagoCheckoutAprobado("ONLINE-V-000001");
        assertEquals(Estado.APPROVED, stored.get().getEstado());
    }

    @Test
    void invalidWebhookIsRejectedAndUnknownReferenceIgnored() {
        when(gateway.parseWebhook(anyString(), any())).thenThrow(new NequiInvalidWebhookException("mala"));
        assertThrows(NequiInvalidWebhookException.class, () -> service.handleWebhook("x", Map.of()));

        reset(gateway);
        when(gateway.parseWebhook(anyString(), any())).thenReturn(new NequiWebhookNotification("desconocida"));
        when(payments.findByProveedorAndReferenciaComercio(anyString(), anyString())).thenReturn(Optional.empty());
        assertDoesNotThrow(() -> service.handleWebhook("{}", Map.of()));
        verify(gateway, never()).getStatus(anyString(), anyString());
    }
}
