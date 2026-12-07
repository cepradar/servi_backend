package com.inventory.service;

import com.inventory.model.Factura;
import org.springframework.stereotype.Service;

/** Envía al cliente la factura (PDF y XML) por correo. Requiere spring.mail.* configurado. */
@Service
public class FacturaEmailService {

    private final EmailDeliveryService emailDelivery;
    private final DocumentoGeneradorService documentos;
    private final FacturacionElectronicaService facturacion;
    private final DianTransmisionService transmision;

    public FacturaEmailService(EmailDeliveryService emailDelivery, DocumentoGeneradorService documentos,
                               FacturacionElectronicaService facturacion, DianTransmisionService transmision) {
        this.emailDelivery = emailDelivery;
        this.documentos = documentos;
        this.facturacion = facturacion;
        this.transmision = transmision;
    }

    /** Devuelve el correo al que se envió. */
    public String enviar(Factura f, String destinoOpcional) throws Exception {
        FacturacionElectronicaService.FacturaContexto contexto = facturacion.cargarContexto(f);
        String destino = destinoOpcional != null && !destinoOpcional.isBlank() ? destinoOpcional
            : contexto.getCliente() != null ? contexto.getCliente().getEmail() : null;
        if (destino == null || destino.isBlank()) {
            throw new IllegalStateException(
                "El cliente no tiene correo registrado. Indique un correo válido para enviar el documento.");
        }
        byte[] pdf = documentos.generarFacturaElectronica(f);
        return emailDelivery.enviarAdjunto(destino, "Factura " + f.getConsecutivoDian(),
            "Adjuntamos la representación gráfica del documento " + f.getConsecutivoDian()
                + ". La validez fiscal depende de la autorización y respuesta de la DIAN.",
            f.getConsecutivoDian() + ".pdf", pdf);
    }
}
