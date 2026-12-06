package com.inventory.dto;

import com.inventory.model.PagoTransaccion;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Vista pública de un pago: no incluye referencias del proveedor ni datos personales. */
public class NequiPaymentStatusDto {

    private final String saleReference;
    private final String status;
    private final BigDecimal amount;
    private final String currency;
    private final boolean canRetry;
    private final LocalDateTime createdAt;
    private final LocalDateTime expiresAt;
    private final LocalDateTime updatedAt;

    public NequiPaymentStatusDto(PagoTransaccion payment) {
        PagoTransaccion.Estado state = payment.getEstado();
        this.saleReference = payment.getVenta() != null
                ? payment.getVenta().getId()
                : payment.getOrdenDeServicio().getId();
        // CREATING es un detalle interno: para el cliente el cobro está en proceso.
        this.status = state == PagoTransaccion.Estado.CREATING ? PagoTransaccion.Estado.PENDING.name() : state.name();
        this.amount = payment.getMonto();
        this.currency = payment.getMoneda();
        boolean originPending = payment.getVenta() != null
                ? "ABIERTA".equals(payment.getVenta().getEstado()) && payment.getVenta().isActivo()
                : payment.getOrdenDeServicio() != null
                    && payment.getOrdenDeServicio().isActivo()
                    && !payment.getOrdenDeServicio().isPagoConfirmado();
        this.canRetry = !state.isActive() && originPending;
        this.createdAt = payment.getCreadoEn();
        this.expiresAt = payment.getExpiraEn();
        this.updatedAt = payment.getActualizadoEn();
    }

    public String getSaleReference() { return saleReference; }
    public String getStatus() { return status; }
    public BigDecimal getAmount() { return amount; }
    public String getCurrency() { return currency; }
    public boolean isCanRetry() { return canRetry; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getExpiresAt() { return expiresAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
