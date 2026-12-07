package com.inventory.service;

import com.inventory.dto.EmailConfigurationDto;
import com.inventory.dto.EmailConfigurationRequest;
import com.inventory.model.EmailConfiguration;
import com.inventory.repository.EmailConfigurationRepository;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Properties;

@Service
public class EmailConfigurationService {

    private static final long CONFIGURATION_ID = 1L;

    private final EmailConfigurationRepository repository;
    private final EmailCredentialCipher cipher;
    private final String environmentHost;
    private final int environmentPort;
    private final String environmentUsername;
    private final String environmentPassword;
    private final String environmentSender;

    public EmailConfigurationService(
            EmailConfigurationRepository repository,
            @Value("${EMAIL_ENCRYPTION_KEY:}") String encryptionKey,
            @Value("${spring.mail.host:}") String environmentHost,
            @Value("${spring.mail.port:587}") int environmentPort,
            @Value("${spring.mail.username:}") String environmentUsername,
            @Value("${spring.mail.password:}") String environmentPassword,
            @Value("${EMAIL_SENDER:${spring.mail.username:}}") String environmentSender) {
        this.repository = repository;
        this.cipher = new EmailCredentialCipher(encryptionKey);
        this.environmentHost = environmentHost;
        this.environmentPort = environmentPort;
        this.environmentUsername = environmentUsername;
        this.environmentPassword = environmentPassword;
        this.environmentSender = environmentSender;
    }

    @Transactional(readOnly = true)
    public EmailConfigurationDto obtener() {
        return repository.findById(CONFIGURATION_ID).map(this::toDto).orElseGet(this::environmentConfiguration);
    }

    @Transactional
    public EmailConfigurationDto guardar(EmailConfigurationRequest request) {
        validate(request);
        EmailConfiguration config = repository.findById(CONFIGURATION_ID).orElseGet(EmailConfiguration::new);
        config.setId(CONFIGURATION_ID);
        config.setHost(request.host().trim());
        config.setPort(request.port());
        config.setUsername(trimToNull(request.username()));
        config.setSenderEmail(request.senderEmail().trim());
        config.setSenderName(trimToNull(request.senderName()));
        config.setStartTls(request.startTls() == null || request.startTls());
        if (request.password() != null && !request.password().isBlank()) {
            config.setEncryptedPassword(cipher.encrypt(request.password()));
        } else if (config.getEncryptedPassword() == null && !hasText(environmentPassword)) {
            throw new IllegalArgumentException("La contraseña SMTP es obligatoria para una nueva configuración");
        }
        return toDto(repository.save(config));
    }

    public JavaMailSender crearSender() {
        EmailConfiguration config = repository.findById(CONFIGURATION_ID).orElse(null);
        String host = config != null ? config.getHost() : environmentHost;
        int port = config != null ? config.getPort() : environmentPort;
        String username = config != null ? config.getUsername() : environmentUsername;
        String password = config != null && hasText(config.getEncryptedPassword())
                ? cipher.decrypt(config.getEncryptedPassword()) : environmentPassword;
        if (!hasText(host) || !hasText(password)) {
            throw new IllegalStateException("Configure host y contraseña SMTP antes de enviar correos");
        }

        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost(host);
        sender.setPort(port);
        sender.setUsername(username);
        sender.setPassword(password);
        sender.setDefaultEncoding(StandardCharsets.UTF_8.name());
        Properties properties = sender.getJavaMailProperties();
        properties.put("mail.smtp.auth", hasText(username));
        properties.put("mail.smtp.starttls.enable", config != null ? config.isStartTls() : true);
        properties.put("mail.smtp.connectiontimeout", "10000");
        properties.put("mail.smtp.timeout", "10000");
        properties.put("mail.smtp.writetimeout", "10000");
        return sender;
    }

    public void enviarPrueba(String destination) throws Exception {
        validateEmail(destination);
        EmailConfigurationDto config = obtener();
        JavaMailSender sender = crearSender();
        MimeMessage message = sender.createMimeMessage();
        message.setFrom(new InternetAddress(config.senderEmail(), config.senderName(), StandardCharsets.UTF_8.name()));
        message.setRecipients(jakarta.mail.Message.RecipientType.TO, InternetAddress.parse(destination.trim()));
        message.setSubject("Prueba de configuración de correo", StandardCharsets.UTF_8.name());
        message.setText("La configuración de correo de Inventory Management funciona correctamente.",
                StandardCharsets.UTF_8.name());
        sender.send(message);
    }

    public String obtenerRemitente() {
        return obtener().senderEmail();
    }

    private EmailConfigurationDto toDto(EmailConfiguration config) {
        boolean passwordConfigured = hasText(config.getEncryptedPassword()) || hasText(environmentPassword);
        boolean configured = hasText(config.getHost()) && config.getPort() != null
                && hasText(config.getSenderEmail()) && passwordConfigured;
        return new EmailConfigurationDto(config.getHost(), config.getPort(), config.getUsername(),
                config.getSenderEmail(), config.getSenderName(), config.isStartTls(), passwordConfigured, configured);
    }

    private EmailConfigurationDto environmentConfiguration() {
        boolean configured = hasText(environmentHost) && hasText(environmentPassword) && hasText(environmentSender);
        return new EmailConfigurationDto(environmentHost, environmentPort, environmentUsername,
                environmentSender, "", true, hasText(environmentPassword), configured);
    }

    private void validate(EmailConfigurationRequest request) {
        if (request == null || !hasText(request.host()) || request.port() == null
                || request.port() < 1 || request.port() > 65535 || !hasText(request.senderEmail())) {
            throw new IllegalArgumentException("Host, puerto válido y correo remitente son obligatorios");
        }
        validateEmail(request.senderEmail());
        if (request.password() != null && !request.password().isBlank() && !cipher.isConfigured()) {
            throw new IllegalStateException("Defina EMAIL_ENCRYPTION_KEY antes de guardar una contraseña SMTP");
        }
    }

    private void validateEmail(String email) {
        try {
            InternetAddress address = new InternetAddress(email.trim());
            address.validate();
        } catch (Exception e) {
            throw new IllegalArgumentException("El correo electrónico no tiene un formato válido");
        }
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}