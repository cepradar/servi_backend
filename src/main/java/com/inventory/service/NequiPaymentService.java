package com.inventory.service;

import com.inventory.config.NequiProperties;
import com.inventory.dto.NequiPaymentRequest;
import com.inventory.dto.NequiPaymentStatusDto;
import com.inventory.exception.NequiPaymentException;
import com.inventory.model.PagoTransaccion;
import com.inventory.model.PagoTransaccion.Estado;
import com.inventory.model.Venta;
import com.inventory.payment.nequi.NequiCreatePaymentCommand;
import com.inventory.payment.nequi.NequiCreatePaymentResult;
import com.inventory.payment.nequi.NequiGateway;
import com.inventory.payment.nequi.NequiNotAvailableException;
import com.inventory.payment.nequi.NequiRejectedException;
import com.inventory.payment.nequi.NequiStatusResult;
import com.inventory.payment.nequi.NequiUncertainException;
import com.inventory.payment.nequi.NequiWebhookNotification;
import com.inventory.repository.PagoTransaccionRepository;
import com.inventory.repository.VentaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * Orquesta los cobros Nequi Push. Las llamadas HTTP al proveedor se hacen siempre fuera de una
 * transacción de base de datos; cada cambio de estado se confirma en una transacción corta con
 * bloqueo de fila, de modo que los reintentos, notificaciones duplicadas y solicitudes simultáneas
 * no produzcan cobros ni efectos comerciales dobles.
 */
@Service
public class NequiPaymentService {

    static final String PROVIDER = "NEQUI";
    private static final String CURRENCY = "COP";
    private static final Logger log = LoggerFactory.getLogger(NequiPaymentService.class);

    private final NequiGateway gateway;
    private final NequiProperties properties;
    private final PagoTransaccionRepository paymentRepository;
    private final VentaRepository ventaRepository;
    private final VentasService ventasService;
    private final OrdenDeServicioService ordenDeServicioService;
    private final TransactionTemplate tx;

    public NequiPaymentService(NequiGateway gateway,
                               NequiProperties properties,
                               PagoTransaccionRepository paymentRepository,
                               VentaRepository ventaRepository,
                               VentasService ventasService,
                               OrdenDeServicioService ordenDeServicioService,
                               PlatformTransactionManager transactionManager) {
        this.gateway = gateway;
        this.properties = properties;
        this.paymentRepository = paymentRepository;
        this.ventaRepository = ventaRepository;
        this.ventasService = ventasService;
        this.ordenDeServicioService = ordenDeServicioService;
        this.tx = new TransactionTemplate(transactionManager);
    }

    private record Prepared(Long paymentId, boolean callProvider, NequiCreatePaymentCommand command,
                            NequiPaymentStatusDto dto) {
    }

    private record Snapshot(Long id, Estado state, String merchantReference, String externalReference,
                            LocalDateTime createdAt, LocalDateTime lastCheckAt) {
    }

    /** Inicia un cobro ecommerce o devuelve el existente cuando la solicitud es un reintento. */
    public NequiPaymentStatusDto initiate(String username, String saleId, NequiPaymentRequest request) {
        return initiateInternal(username, false, saleId, request, false);
    }

    /** Inicia un cobro Nequi para una venta registrada desde los módulos operativos. */
    public NequiPaymentStatusDto initiateOperational(String username, boolean admin,
                                                      String saleId, NequiPaymentRequest request) {
        return initiateInternal(username, true, saleId, request, admin);
    }

    private NequiPaymentStatusDto initiateInternal(String username, boolean operational,
                                                    String saleId, NequiPaymentRequest request, boolean admin) {
        properties.validate();

        String idempotencyKey = UUID.fromString(request.getIdempotencyKey()).toString();
        Prepared prepared;
        try {
            prepared = tx.execute(status -> prepare(username, operational, admin,
                    saleId, request.getPhoneNumber(), idempotencyKey));
        } catch (DataIntegrityViolationException race) {
            // Otra solicitud ganó la restricción única: se devuelve su resultado sin cobrar de nuevo.
            prepared = tx.execute(status -> existingForRetry(username, operational, admin, saleId, idempotencyKey));
        }
        if (prepared == null) {
            throw new IllegalStateException("No fue posible registrar el pago.");
        }
        if (!prepared.callProvider()) {
            return prepared.dto();
        }

        Long paymentId = prepared.paymentId();
        try {
            NequiCreatePaymentResult result = gateway.createPayment(prepared.command());
            markCreated(paymentId, result == null ? null : result.externalReference());
        } catch (NequiNotAvailableException e) {
            markFailed(paymentId, e.getCode());
            throw new NequiPaymentException(HttpStatus.SERVICE_UNAVAILABLE, e.getCode(),
                    "El pago con Nequi no está disponible en este momento.");
        } catch (NequiRejectedException e) {
            markFailed(paymentId, e.getCode());
        } catch (NequiUncertainException e) {
            markUncertain(paymentId, e.getCode());
        } catch (RuntimeException e) {
            log.warn("Respuesta inesperada al crear el cobro Nequi del pago {}", paymentId);
            markUncertain(paymentId, "NEQUI_UNEXPECTED_RESPONSE");
        }
        return readDto(paymentId);
    }

    /** Consulta el pago más reciente de una compra propia, verificando con Nequi si sigue en curso. */
    public NequiPaymentStatusDto getStatus(String username, String saleId) {
        return getStatusInternal(username, false, saleId, false);
    }

    public NequiPaymentStatusDto getOperationalStatus(String username, boolean admin, String saleId) {
        return getStatusInternal(username, true, saleId, admin);
    }

    public NequiPaymentStatusDto initiateOrder(String username, boolean admin,
                                                String orderId, NequiPaymentRequest request) {
        properties.validate();
        String idempotencyKey = UUID.fromString(request.getIdempotencyKey()).toString();
        Prepared prepared;
        try {
            prepared = tx.execute(status -> prepareOrder(username, admin, orderId,
                    request.getPhoneNumber(), idempotencyKey));
        } catch (DataIntegrityViolationException race) {
            prepared = tx.execute(status -> existingOrderForRetry(username, admin, orderId, idempotencyKey));
        }
        if (prepared == null) {
            throw new IllegalStateException("No fue posible registrar el pago.");
        }
        if (!prepared.callProvider()) return prepared.dto();
        try {
            NequiCreatePaymentResult result = gateway.createPayment(prepared.command());
            markCreated(prepared.paymentId(), result == null ? null : result.externalReference());
        } catch (NequiNotAvailableException e) {
            markFailed(prepared.paymentId(), e.getCode());
            throw new NequiPaymentException(HttpStatus.SERVICE_UNAVAILABLE, e.getCode(),
                    "El pago con Nequi no está disponible en este momento.");
        } catch (NequiRejectedException e) {
            markFailed(prepared.paymentId(), e.getCode());
        } catch (NequiUncertainException e) {
            markUncertain(prepared.paymentId(), e.getCode());
        } catch (RuntimeException e) {
            log.warn("Respuesta inesperada al crear el cobro Nequi de la orden {}", orderId);
            markUncertain(prepared.paymentId(), "NEQUI_UNEXPECTED_RESPONSE");
        }
        return readDto(prepared.paymentId());
    }

    public NequiPaymentStatusDto getOrderStatus(String username, boolean admin, String orderId) {
        PagoTransaccion latest = tx.execute(status -> {
            ordenDeServicioService.prepararPagoNequiOrden(orderId, username, admin);
            return paymentRepository.findFirstByOrdenDeServicio_IdOrderByIdDesc(orderId).orElse(null);
        });
        if (latest == null) {
            throw new NequiPaymentException(HttpStatus.NOT_FOUND, "NEQUI_PAYMENT_NOT_FOUND",
                    "No hay pagos registrados para esta orden.");
        }
        refresh(latest.getId(), false);
        return readDto(latest.getId());
    }

    private NequiPaymentStatusDto getStatusInternal(String username, boolean operational,
                                                     String saleId, boolean admin) {
        PagoTransaccion latest = tx.execute(status -> {
            Venta sale = requireOwnedSale(username, operational, admin, saleId);
            return paymentRepository.findFirstByVenta_IdOrderByIdDesc(sale.getId()).orElse(null);
        });
        if (latest == null) {
            throw new NequiPaymentException(HttpStatus.NOT_FOUND, "NEQUI_PAYMENT_NOT_FOUND",
                    "No hay pagos registrados para esta compra.");
        }
        refresh(latest.getId(), false);
        return readDto(latest.getId());
    }

    /**
     * Procesa una notificación. Su contenido solo identifica la transacción: el resultado se obtiene
     * siempre mediante la consulta autenticada de estado.
     */
    public void handleWebhook(String rawBody, Map<String, String> headers) {
        NequiWebhookNotification notification = gateway.parseWebhook(rawBody, headers);
        if (notification == null || notification.merchantReference() == null
                || notification.merchantReference().isBlank()) {
            throw new com.inventory.payment.nequi.NequiInvalidWebhookException("Notificación sin referencia.");
        }
        PagoTransaccion payment = paymentRepository
                .findByProveedorAndReferenciaComercio(PROVIDER, notification.merchantReference()).orElse(null);
        if (payment == null) {
            log.warn("Notificación Nequi para una referencia desconocida");
            return;
        }
        refresh(payment.getId(), true);
    }

    // ---------------------------------------------------------------- preparación

    private Prepared prepare(String username, boolean operational, boolean admin,
                             String saleId, String phone, String idempotencyKey) {
        Venta sale = ventaRepository.findByIdForUpdate(saleId)
                .orElseThrow(() -> new NequiPaymentException(HttpStatus.NOT_FOUND, "SALE_NOT_FOUND",
                        "La compra no existe."));
        requireSaleAccess(sale, username, operational, admin);

        PagoTransaccion sameKey = paymentRepository.findByClaveIdempotencia(idempotencyKey).orElse(null);
        if (sameKey != null) {
            if (sameKey.getVenta() == null || !sameKey.getVenta().getId().equals(sale.getId())) {
                throw new NequiPaymentException(HttpStatus.CONFLICT, "IDEMPOTENCY_KEY_REUSED",
                        "La clave de reintento ya fue usada para otra compra.");
            }
            return new Prepared(sameKey.getId(), false, null, new NequiPaymentStatusDto(sameKey));
        }

        PagoTransaccion latest = paymentRepository.findFirstByVenta_IdOrderByIdDesc(sale.getId()).orElse(null);
        if (latest != null && latest.getEstado().isActive()) {
            return new Prepared(latest.getId(), false, null, new NequiPaymentStatusDto(latest));
        }

        if (!sale.isActivo() || !"ABIERTA".equals(sale.getEstado())) {
            throw new NequiPaymentException(HttpStatus.CONFLICT, "SALE_NOT_PAYABLE",
                    "La compra no admite un nuevo pago.");
        }
        BigDecimal amount = sale.getTotalVenta();
        if (amount == null || amount.signum() <= 0) {
            throw new NequiPaymentException(HttpStatus.CONFLICT, "SALE_NOT_PAYABLE",
                    "La compra no tiene un total válido.");
        }
        amount = amount.setScale(2, RoundingMode.HALF_UP);

        LocalDateTime now = LocalDateTime.now();
        PagoTransaccion payment = new PagoTransaccion();
        payment.setVenta(sale);
        payment.setProveedor(PROVIDER);
        payment.setReferenciaComercio(UUID.randomUUID().toString());
        payment.setClaveIdempotencia(idempotencyKey);
        payment.setEstado(Estado.CREATING);
        payment.setMonto(amount);
        payment.setMoneda(CURRENCY);
        payment.setTelefonoUltimos4(phone.substring(phone.length() - 4));
        if (operational) {
            sale.setFormaPago(PROVIDER);
            ventaRepository.save(sale);
        }
        payment.setCreadoEn(now);
        payment.setActualizadoEn(now);
        payment.setExpiraEn(now.plusMinutes(properties.getPaymentExpiryMinutes()));
        PagoTransaccion saved = paymentRepository.saveAndFlush(payment);

        NequiCreatePaymentCommand command = new NequiCreatePaymentCommand(
                saved.getReferenciaComercio(), amount, CURRENCY, phone, saved.getExpiraEn());
        return new Prepared(saved.getId(), true, command, new NequiPaymentStatusDto(saved));
    }

    private Prepared prepareOrder(String username, boolean admin, String orderId,
                                  String phone, String idempotencyKey) {
        var order = ordenDeServicioService.prepararPagoNequiOrden(orderId, username, admin);
        if (order.isPagoConfirmado()) {
            throw new NequiPaymentException(HttpStatus.CONFLICT, "ORDER_NOT_PAYABLE",
                    "La orden ya tiene un pago confirmado.");
        }
        PagoTransaccion sameKey = paymentRepository.findByClaveIdempotencia(idempotencyKey).orElse(null);
        if (sameKey != null) {
            if (sameKey.getOrdenDeServicio() == null || !sameKey.getOrdenDeServicio().getId().equals(orderId)) {
                throw new NequiPaymentException(HttpStatus.CONFLICT, "IDEMPOTENCY_KEY_REUSED",
                        "La clave de reintento ya fue usada para otro cobro.");
            }
            return new Prepared(sameKey.getId(), false, null, new NequiPaymentStatusDto(sameKey));
        }
        PagoTransaccion latest = paymentRepository.findFirstByOrdenDeServicio_IdOrderByIdDesc(orderId).orElse(null);
        if (latest != null && latest.getEstado().isActive()) {
            return new Prepared(latest.getId(), false, null, new NequiPaymentStatusDto(latest));
        }
        BigDecimal amount = ordenDeServicioService.calcularMontoPendientePago(orderId)
                .setScale(2, RoundingMode.HALF_UP);
        if (amount.signum() <= 0) {
            throw new NequiPaymentException(HttpStatus.CONFLICT, "ORDER_NOT_PAYABLE",
                    "La orden no tiene un monto pendiente para cobrar.");
        }
        LocalDateTime now = LocalDateTime.now();
        PagoTransaccion payment = new PagoTransaccion();
        payment.setOrdenDeServicio(order);
        payment.setProveedor(PROVIDER);
        payment.setReferenciaComercio(UUID.randomUUID().toString());
        payment.setClaveIdempotencia(idempotencyKey);
        payment.setEstado(Estado.CREATING);
        payment.setMonto(amount);
        payment.setMoneda(CURRENCY);
        payment.setTelefonoUltimos4(phone.substring(phone.length() - 4));
        payment.setCreadoEn(now);
        payment.setActualizadoEn(now);
        payment.setExpiraEn(now.plusMinutes(properties.getPaymentExpiryMinutes()));
        PagoTransaccion saved = paymentRepository.saveAndFlush(payment);
        NequiCreatePaymentCommand command = new NequiCreatePaymentCommand(
                saved.getReferenciaComercio(), amount, CURRENCY, phone, saved.getExpiraEn());
        return new Prepared(saved.getId(), true, command, new NequiPaymentStatusDto(saved));
    }

    private Prepared existingOrderForRetry(String username, boolean admin, String orderId, String idempotencyKey) {
        ordenDeServicioService.prepararPagoNequiOrden(orderId, username, admin);
        PagoTransaccion payment = paymentRepository.findByClaveIdempotencia(idempotencyKey)
                .or(() -> paymentRepository.findFirstByOrdenDeServicio_IdOrderByIdDesc(orderId))
                .orElseThrow(() -> new NequiPaymentException(HttpStatus.CONFLICT, "PAYMENT_IN_PROGRESS",
                        "Ya hay un pago en curso para esta orden."));
        if (payment.getOrdenDeServicio() == null || !payment.getOrdenDeServicio().getId().equals(orderId)) {
            throw new NequiPaymentException(HttpStatus.CONFLICT, "IDEMPOTENCY_KEY_REUSED",
                    "La clave de reintento ya fue usada para otro cobro.");
        }
        return new Prepared(payment.getId(), false, null, new NequiPaymentStatusDto(payment));
    }

    private Prepared existingForRetry(String username, boolean operational, boolean admin,
                                      String saleId, String idempotencyKey) {
        Venta sale = requireOwnedSale(username, operational, admin, saleId);
        PagoTransaccion payment = paymentRepository.findByClaveIdempotencia(idempotencyKey)
                .or(() -> paymentRepository.findFirstByVenta_IdOrderByIdDesc(sale.getId()))
                .orElseThrow(() -> new NequiPaymentException(HttpStatus.CONFLICT, "PAYMENT_IN_PROGRESS",
                        "Ya hay un pago en curso para esta compra."));
        if (payment.getVenta() == null || !payment.getVenta().getId().equals(sale.getId())) {
            throw new NequiPaymentException(HttpStatus.CONFLICT, "IDEMPOTENCY_KEY_REUSED",
                    "La clave de reintento ya fue usada para otra compra.");
        }
        return new Prepared(payment.getId(), false, null, new NequiPaymentStatusDto(payment));
    }

    private Venta requireOwnedSale(String username, boolean operational, boolean admin, String saleId) {
        Venta sale = ventaRepository.findById(saleId)
                .orElseThrow(() -> new NequiPaymentException(HttpStatus.NOT_FOUND, "SALE_NOT_FOUND",
                        "La compra no existe."));
        requireSaleAccess(sale, username, operational, admin);
        return sale;
    }

    private void requireSaleAccess(Venta sale, String username, boolean operational, boolean admin) {
        try {
            if (operational) {
                if (sale.getCheckoutKey() != null) {
                    throw new NequiPaymentException(HttpStatus.NOT_FOUND, "SALE_NOT_FOUND", "La compra no existe.");
                }
                ventasService.validarAccesoPagoVenta(sale, username, admin);
                return;
            }
            if (sale.getCheckoutKey() == null || !isOwner(sale, username)) {
                throw new NequiPaymentException(HttpStatus.NOT_FOUND, "SALE_NOT_FOUND", "La compra no existe.");
            }
        } catch (org.springframework.security.access.AccessDeniedException e) {
            throw new NequiPaymentException(HttpStatus.NOT_FOUND, "SALE_NOT_FOUND", "La compra no existe.");
        }
    }

    private static boolean isOwner(Venta sale, String username) {
        return username != null && sale.getUsuario() != null && username.equals(sale.getUsuario().getUsername());
    }

    // ---------------------------------------------------------------- transiciones tras crear

    private void markCreated(Long paymentId, String externalReference) {
        lockedUpdate(paymentId, payment -> {
            if (payment.getEstado() != Estado.CREATING) {
                return;
            }
            if (externalReference != null && !externalReference.isBlank()) {
                payment.setReferenciaExterna(externalReference);
            }
            payment.setEstado(Estado.PENDING);
        });
    }

    private void markFailed(Long paymentId, String code) {
        lockedUpdate(paymentId, payment -> {
            if (payment.getEstado() != Estado.CREATING) {
                return;
            }
            payment.setEstado(Estado.FAILED);
            payment.setCodigoResultado(code);
            payment.setResueltoEn(LocalDateTime.now());
        });
    }

    private void markUncertain(Long paymentId, String code) {
        lockedUpdate(paymentId, payment -> {
            if (payment.getEstado() != Estado.CREATING) {
                return;
            }
            payment.setEstado(Estado.UNCERTAIN);
            payment.setCodigoResultado(code);
        });
    }

    private void lockedUpdate(Long paymentId, java.util.function.Consumer<PagoTransaccion> change) {
        tx.executeWithoutResult(status -> {
            PagoTransaccion payment = paymentRepository.findByIdForUpdate(paymentId).orElseThrow();
            change.accept(payment);
            payment.setActualizadoEn(LocalDateTime.now());
            paymentRepository.save(payment);
        });
    }

    private NequiPaymentStatusDto readDto(Long paymentId) {
        return tx.execute(status -> new NequiPaymentStatusDto(paymentRepository.findById(paymentId).orElseThrow()));
    }

    // ---------------------------------------------------------------- verificación con el proveedor

    private void refresh(Long paymentId, boolean force) {
        Snapshot snapshot = tx.execute(status -> {
            PagoTransaccion p = paymentRepository.findById(paymentId).orElseThrow();
            return new Snapshot(p.getId(), p.getEstado(), p.getReferenciaComercio(), p.getReferenciaExterna(),
                    p.getCreadoEn(), p.getUltimaConsultaEn());
        });
        if (snapshot == null) {
            return;
        }
        if (snapshot.state() == Estado.APPROVED) {
            settleSale(paymentId);
            return;
        }
        if (snapshot.state().isFinal()) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        if (snapshot.state() == Estado.CREATING
                && snapshot.createdAt().plusSeconds(properties.getStuckCreationSeconds()).isAfter(now)) {
            return; // la creación aún puede estar en curso en otra solicitud
        }
        if (!force && snapshot.lastCheckAt() != null
                && snapshot.lastCheckAt().plusSeconds(properties.getMinStatusCheckIntervalSeconds()).isAfter(now)) {
            return;
        }

        NequiStatusResult result;
        try {
            result = gateway.getStatus(snapshot.merchantReference(), snapshot.externalReference());
        } catch (RuntimeException e) {
            log.warn("No se pudo consultar el estado del pago {}: {}", paymentId, e.getClass().getSimpleName());
            lockedUpdate(paymentId, payment -> {
                payment.setUltimaConsultaEn(LocalDateTime.now());
                payment.setIntentosConsulta(payment.getIntentosConsulta() + 1);
                if (payment.getEstado() == Estado.CREATING) {
                    payment.setEstado(Estado.UNCERTAIN);
                }
            });
            return;
        }

        boolean approved = Boolean.TRUE.equals(tx.execute(status -> applyStatus(paymentId, result)));
        if (approved) {
            settleSale(paymentId);
        }
    }

    /** Devuelve true cuando el pago queda aprobado tras validar coherencia con lo persistido. */
    private boolean applyStatus(Long paymentId, NequiStatusResult result) {
        PagoTransaccion payment = paymentRepository.findByIdForUpdate(paymentId).orElseThrow();
        LocalDateTime now = LocalDateTime.now();
        payment.setUltimaConsultaEn(now);
        payment.setIntentosConsulta(payment.getIntentosConsulta() + 1);
        payment.setActualizadoEn(now);

        if (payment.getEstado().isFinal()) {
            paymentRepository.save(payment);
            return payment.getEstado() == Estado.APPROVED;
        }

        if (result == null || result.status() == null) {
            moveToUncertain(payment);
            paymentRepository.save(payment);
            return false;
        }

        if (!isCoherent(payment, result)) {
            payment.setRequiereRevision(true);
            payment.setCodigoResultado("PROVIDER_DATA_MISMATCH");
            moveToUncertain(payment);
            paymentRepository.save(payment);
            log.warn("Datos inconsistentes del proveedor para el pago {}", payment.getId());
            return false;
        }
        if (payment.getReferenciaExterna() == null && result.externalReference() != null
                && !result.externalReference().isBlank()) {
            payment.setReferenciaExterna(result.externalReference());
        }

        switch (result.status()) {
            case APPROVED -> {
                payment.setEstado(Estado.APPROVED);
                payment.setResueltoEn(now);
            }
            case REJECTED -> resolve(payment, Estado.REJECTED, now);
            case EXPIRED -> resolve(payment, Estado.EXPIRED, now);
            case CANCELLED -> resolve(payment, Estado.CANCELLED, now);
            case PENDING -> payment.setEstado(Estado.PENDING);
            case UNKNOWN -> moveToUncertain(payment);
        }
        paymentRepository.save(payment);
        return payment.getEstado() == Estado.APPROVED;
    }

    private static void resolve(PagoTransaccion payment, Estado state, LocalDateTime now) {
        payment.setEstado(state);
        payment.setResueltoEn(now);
    }

    private static void moveToUncertain(PagoTransaccion payment) {
        if (payment.getEstado() == Estado.CREATING) {
            payment.setEstado(Estado.UNCERTAIN);
        }
    }

    private static boolean isCoherent(PagoTransaccion payment, NequiStatusResult result) {
        if (result.amount() != null && result.amount().compareTo(payment.getMonto()) != 0) {
            return false;
        }
        if (result.currency() != null && !result.currency().equalsIgnoreCase(payment.getMoneda())) {
            return false;
        }
        return result.externalReference() == null || payment.getReferenciaExterna() == null
                || result.externalReference().equals(payment.getReferenciaExterna());
    }

    /** Aplica la aprobación a la venta una sola vez; si no es posible, deja el pago marcado para revisión. */
    private void settleSale(Long paymentId) {
        try {
            tx.executeWithoutResult(status -> {
                PagoTransaccion payment = paymentRepository.findById(paymentId).orElseThrow();
                if (payment.getVenta() != null) {
                    ventasService.confirmarPagoCheckoutAprobado(payment.getVenta().getId());
                } else if (payment.getOrdenDeServicio() != null) {
                    ordenDeServicioService.confirmarPagoNequiOrden(payment.getOrdenDeServicio().getId());
                } else {
                    throw new IllegalStateException("La transacción no tiene origen.");
                }
                if ("SALE_NOT_SETTLED".equals(payment.getCodigoResultado())) {
                    payment.setRequiereRevision(false);
                    payment.setCodigoResultado(null);
                    paymentRepository.save(payment);
                }
            });
        } catch (RuntimeException e) {
            log.error("Pago {} aprobado, pero la venta no pudo marcarse como pagada: {}",
                    paymentId, e.getClass().getSimpleName());
            lockedUpdate(paymentId, payment -> {
                payment.setRequiereRevision(true);
                payment.setCodigoResultado("SALE_NOT_SETTLED");
            });
        }
    }
}
