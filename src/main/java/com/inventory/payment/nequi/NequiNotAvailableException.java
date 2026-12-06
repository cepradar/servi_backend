package com.inventory.payment.nequi;

/** Falta configuración o el adaptador del contrato oficial; no se realizó ninguna llamada al proveedor. */
public class NequiNotAvailableException extends NequiGatewayException {
    public NequiNotAvailableException(String code, String message) {
        super(code, message);
    }
}
