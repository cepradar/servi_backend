package com.inventory.payment.nequi;

import java.math.BigDecimal;

/** Estado normalizado; amount y currency son opcionales y, si vienen, se contrastan con lo persistido. */
public record NequiStatusResult(
        NequiPaymentStatus status,
        String externalReference,
        BigDecimal amount,
        String currency) {
}
