package com.inventory.service;

import com.inventory.model.Factura;
import org.junit.jupiter.api.Test;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FacturaEmailServiceTest {

    @Test
    void enviaDocumentoInternoSinXmlNiAfirmacionDeValidacion() throws Exception {
        EmailDeliveryService emailDelivery = mock(EmailDeliveryService.class);
        DocumentoGeneradorService documentos = mock(DocumentoGeneradorService.class);
        DianTransmisionService transmision = mock(DianTransmisionService.class);
        FacturaEmailService service = new FacturaEmailService(emailDelivery, documentos,
                mock(FacturacionElectronicaService.class), transmision);
        Factura factura = new Factura();
        factura.setConsecutivoDian("FE-000001");
        when(documentos.generarFacturaElectronica(factura)).thenReturn(new byte[] {1, 2, 3});

        service.enviar(factura, "cliente@example.test");

        verify(emailDelivery).enviarAdjunto(eq("cliente@example.test"), eq("Factura FE-000001"), any(),
            eq("FE-000001.pdf"), eq(new byte[] {1, 2, 3}));
        verify(transmision, never()).obtenerXml(any());
    }
}