package com.inventory.payment.nequi;

/** Timeout, error de red, error 5xx o respuesta ilegible: el cobro pudo haberse creado. */
public class NequiUncertainException extends NequiGatewayException {
    public NequiUncertainException(String code, String message, Throwable cause) {
        super(code, message, cause);
    }
}
