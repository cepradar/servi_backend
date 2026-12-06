package com.inventory.payment.nequi;

import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Adaptador pendiente del contrato oficial de Nequi. Falla de forma explícita y sin tocar la red,
 * para que nunca se simule un cobro. Reemplazar por la implementación HTTP cuando se disponga de la
 * documentación vigente (autenticación, creación de pago Push, consulta de estado, reverso y webhook).
 */
@Component
public class ContractPendingNequiGateway implements NequiGateway {

    static final String CODE = "NEQUI_CONTRACT_NOT_IMPLEMENTED";
    private static final String MESSAGE =
            "El adaptador HTTP de Nequi aún no está implementado: falta el contrato oficial de la API.";

    @Override
    public NequiCreatePaymentResult createPayment(NequiCreatePaymentCommand command) {
        throw new NequiNotAvailableException(CODE, MESSAGE);
    }

    @Override
    public NequiStatusResult getStatus(String merchantReference, String externalReference) {
        throw new NequiNotAvailableException(CODE, MESSAGE);
    }

    @Override
    public NequiWebhookNotification parseWebhook(String rawBody, Map<String, String> headers) {
        throw new NequiNotAvailableException(CODE, MESSAGE);
    }
}
