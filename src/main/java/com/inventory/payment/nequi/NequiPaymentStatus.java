package com.inventory.payment.nequi;

public enum NequiPaymentStatus {
    PENDING, APPROVED, REJECTED, EXPIRED, CANCELLED,
    /** El proveedor no reconoce o no pudo informar el estado; nunca debe tratarse como rechazo. */
    UNKNOWN
}
