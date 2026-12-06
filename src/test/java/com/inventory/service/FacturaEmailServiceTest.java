package com.inventory.service;

import com.inventory.model.Factura;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FacturaEmailServiceTest {

    @Test
    void enviaDocumentoInternoSinXmlNiAfirmacionDeValidacion() throws Exception {
        @SuppressWarnings("unchecked")
        ObjectProvider<JavaMailSender> senderProvider = mock(ObjectProvider.class);
        JavaMailSender sender = mock(JavaMailSender.class);
        DocumentoGeneradorService documentos = mock(DocumentoGeneradorService.class);
        DianTransmisionService transmision = mock(DianTransmisionService.class);
        FacturaEmailService service = new FacturaEmailService(senderProvider, documentos,
                mock(FacturacionElectronicaService.class), transmision);
        ReflectionTestUtils.setField(service, "host", "mail.example.test");
        Factura factura = new Factura();
        factura.setConsecutivoDian("FE-000001");
        MimeMessage message = new MimeMessage(Session.getInstance(new Properties()));
        when(senderProvider.getIfAvailable()).thenReturn(sender);
        when(sender.createMimeMessage()).thenReturn(message);
        when(documentos.generarFacturaElectronica(factura)).thenReturn(new byte[] {1, 2, 3});

        service.enviar(factura, "cliente@example.test");

        message.saveChanges();
        assertEquals("Factura FE-000001", message.getSubject());
        assertTrue(message.getContentType().contains("multipart/"));
        verify(sender).send(message);
        verify(transmision, never()).obtenerXml(any());
    }
}