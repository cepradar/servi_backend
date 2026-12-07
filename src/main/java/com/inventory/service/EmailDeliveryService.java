package com.inventory.service;

import com.inventory.dto.EmailConfigurationDto;
import jakarta.mail.Message;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;

@Service
public class EmailDeliveryService {

    private final EmailConfigurationService configuration;

    public EmailDeliveryService(EmailConfigurationService configuration) {
        this.configuration = configuration;
    }

    public String enviarAdjunto(String destination, String subject, String body,
                                String fileName, byte[] content) throws Exception {
        validateEmail(destination);
        EmailConfigurationDto config = configuration.obtener();
        JavaMailSender sender = configuration.crearSender();
        MimeMessage message = sender.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
        helper.setFrom(new InternetAddress(config.senderEmail(), config.senderName(), StandardCharsets.UTF_8.name()));
        helper.setTo(destination.trim());
        helper.setSubject(subject);
        helper.setText(body);
        helper.addAttachment(fileName.replaceAll("[\\r\\n\\\"]", "_"), new ByteArrayResource(content));
        sender.send(message);
        return destination.trim();
    }

    public void enviarTexto(String destination, String subject, String body) {
        validateEmail(destination);
        EmailConfigurationDto config = configuration.obtener();
        JavaMailSender sender = configuration.crearSender();
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(config.senderEmail());
        message.setTo(destination.trim());
        message.setSubject(subject);
        message.setText(body);
        sender.send(message);
    }

    private void validateEmail(String email) {
        if (!esCorreoValido(email)) {
            throw new IllegalArgumentException(
                    "El correo de destino no es válido. Revise el correo registrado del cliente o indique otro.");
        }
    }

    public boolean esCorreoValido(String email) {
        if (email == null || email.isBlank()) return false;
        try {
            String normalized = email.trim();
            InternetAddress[] addresses = InternetAddress.parse(normalized, true);
            if (addresses.length != 1 || addresses[0].isGroup()) return false;
            InternetAddress address = addresses[0];
            address.validate();
            String parsedAddress = address.getAddress();
            if (!normalized.equals(parsedAddress)) return false;
            int at = parsedAddress.lastIndexOf('@');
            if (at <= 0 || at == parsedAddress.length() - 1) return false;
            String domain = parsedAddress.substring(at + 1);
            return domain.contains(".") && !domain.startsWith(".") && !domain.endsWith(".");
        } catch (Exception ignored) {
            return false;
        }
    }
}