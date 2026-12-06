package com.inventory.payment.nequi;

/** El proveedor confirmó que no creó el cobro (datos inválidos, número sin Nequi, etc.). */
public class NequiRejectedException extends NequiGatewayException {
    public NequiRejectedException(String code, String message) {
        super(code, message);
    }
}
