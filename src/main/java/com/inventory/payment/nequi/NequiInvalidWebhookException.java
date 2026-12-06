package com.inventory.payment.nequi;

public class NequiInvalidWebhookException extends NequiGatewayException {
    public NequiInvalidWebhookException(String message) {
        super("NEQUI_WEBHOOK_INVALID", message);
    }
}
