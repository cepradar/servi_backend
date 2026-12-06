package com.inventory.payment.nequi;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record NequiCreatePaymentCommand(
        String merchantReference,
        BigDecimal amount,
        String currency,
        String phoneNumber,
        LocalDateTime expiresAt) {

    // El número de celular es un dato personal: no debe aparecer en logs.
    @Override
    public String toString() {
        return "NequiCreatePaymentCommand[merchantReference=" + merchantReference
                + ", amount=" + amount + ", currency=" + currency + "]";
    }
}
