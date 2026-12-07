package com.inventory.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

class EmailDeliveryServiceTest {

    private final EmailConfigurationService configuration = mock(EmailConfigurationService.class);
    private final EmailDeliveryService service = new EmailDeliveryService(configuration);

    @Test
    void acceptsAValidSingleAddressWithDomain() {
        assertTrue(service.esCorreoValido(" cliente@example.test "));
    }

    @Test
    void rejectsMissingMalformedOrMultipleAddresses() {
        assertFalse(service.esCorreoValido(null));
        assertFalse(service.esCorreoValido("   "));
        assertFalse(service.esCorreoValido("no-es-correo"));
        assertFalse(service.esCorreoValido("cliente@localhost"));
        assertFalse(service.esCorreoValido("uno@example.test, dos@example.test"));
    }

    @Test
    void throwsBeforeSmtpWhenInteractiveDestinationIsInvalid() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.enviarTexto("correo-invalido", "Asunto", "Mensaje"));

        assertTrue(error.getMessage().contains("correo de destino no es válido"));
        verifyNoInteractions(configuration);
    }
}