package com.inventory.payment.nequi;

import java.util.Map;

/**
 * Puerto hacia la API oficial de pagos con notificación Push de Nequi.
 * Toda la semántica HTTP (rutas, cabeceras, autenticación, esquemas y códigos) debe vivir en el
 * adaptador que implemente esta interfaz, a partir de la documentación oficial vigente.
 */
public interface NequiGateway {

    /**
     * Solicita el cobro Push. Debe lanzar {@link NequiRejectedException} solo cuando el proveedor
     * confirme que NO creó el cobro, y {@link NequiUncertainException} cuando el resultado no pueda
     * determinarse (timeout, error 5xx, respuesta ilegible).
     */
    NequiCreatePaymentResult createPayment(NequiCreatePaymentCommand command);

    /** Consulta autenticada del estado real de una transacción. */
    NequiStatusResult getStatus(String merchantReference, String externalReference);

    /**
     * Extrae y valida el formato de una notificación entrante. Nunca debe usarse su contenido como
     * prueba de pago: la aprobación siempre se confirma con {@link #getStatus}.
     */
    NequiWebhookNotification parseWebhook(String rawBody, Map<String, String> headers);
}
