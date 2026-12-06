package com.inventory.service;

import com.inventory.model.Factura;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

/** Envía al cliente la factura (PDF y XML) por correo. Requiere spring.mail.* configurado. */
@Service
public class FacturaEmailService {

    private final ObjectProvider<JavaMailSender> mailSender;
    private final DocumentoGeneradorService documentos;
    private final FacturacionElectronicaService facturacion;
    private final DianTransmisionService transmision;

    @Value("${spring.mail.host:}")
    private String host;

    @Value("${spring.mail.username:}")
    private String remitente;

    public FacturaEmailService(ObjectProvider<JavaMailSender> mailSender, DocumentoGeneradorService documentos,
                               FacturacionElectronicaService facturacion, DianTransmisionService transmision) {
        this.mailSender = mailSender;
        this.documentos = documentos;
        this.facturacion = facturacion;
        this.transmision = transmision;
    }

    /** Devuelve el correo al que se envió. */
    public String enviar(Factura f, String destinoOpcional) throws Exception {
        JavaMailSender sender = mailSender.getIfAvailable();
        if (sender == null || host == null || host.isBlank()) {
            throw new IllegalStateException("El correo no está configurado (spring.mail.host / MAIL_HOST)");
        }
        String destino = destinoOpcional != null && !destinoOpcional.isBlank() ? destinoOpcional
                : facturacion.cargarContexto(f).getCliente() != null
                        ? facturacion.cargarContexto(f).getCliente().getEmail() : null;
        if (destino == null || destino.isBlank()) {
            throw new IllegalStateException("El cliente no tiene correo registrado");
        }
        byte[] pdf = documentos.generarFacturaElectronica(f);
        MimeMessage msg = sender.createMimeMessage();
        MimeMessageHelper h = new MimeMessageHelper(msg, true, "UTF-8");
        if (remitente != null && !remitente.isBlank()) h.setFrom(remitente);
        h.setTo(destino);
        h.setSubject("Factura " + f.getConsecutivoDian());
        h.setText("Adjuntamos la representación gráfica del documento " + f.getConsecutivoDian()
                + ". La validez fiscal depende de la autorización y respuesta de la DIAN.");
        h.addAttachment(f.getConsecutivoDian() + ".pdf", new ByteArrayResource(pdf));
        sender.send(msg);
        return destino;
    }
}
