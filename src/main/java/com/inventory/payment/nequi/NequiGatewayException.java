package com.inventory.payment.nequi;

public class NequiGatewayException extends RuntimeException {

    private final String code;

    public NequiGatewayException(String code, String message) {
        super(message);
        this.code = code;
    }

    public NequiGatewayException(String code, String message, Throwable cause) {
        super(message, cause);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
