package com.inventory.config;

import com.inventory.payment.nequi.NequiNotAvailableException;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.time.Duration;
import java.util.Locale;
import java.util.Set;

/**
 * Configuración centralizada de Nequi (prefijo {@code nequi}). Por defecto la pasarela está
 * deshabilitada y el resto de la aplicación arranca sin credenciales.
 */
@Component
@ConfigurationProperties(prefix = "nequi")
public class NequiProperties {

    // Hosts productivos publicados por Nequi; en esta fase no pueden usarse.
    private static final Set<String> PRODUCTION_HOSTS = Set.of("api.nequi.com", "oauth.nequi.com");

    private boolean enabled = false;
    private String environment = "SANDBOX";
    private String baseUrl = "";
    private String authUrl = "";
    private String clientId = "";
    private String clientSecret = "";
    private Duration timeout = Duration.ofSeconds(10);
    private int paymentExpiryMinutes = 45;
    private int minStatusCheckIntervalSeconds = 5;
    private int stuckCreationSeconds = 60;

    /** Verifica que la integración pueda usarse con seguridad; no registra valores sensibles. */
    public void validate() {
        if (!enabled) {
            throw new NequiNotAvailableException("NEQUI_DISABLED", "El pago con Nequi no está habilitado.");
        }
        if (!"SANDBOX".equalsIgnoreCase(environment)) {
            throw invalid("Solo se admite el ambiente SANDBOX en esta fase.");
        }
        requireNonBlank(baseUrl, "nequi.base-url");
        requireNonBlank(authUrl, "nequi.auth-url");
        requireNonBlank(clientId, "nequi.client-id");
        requireNonBlank(clientSecret, "nequi.client-secret");
        rejectProductionHost(baseUrl, "nequi.base-url");
        rejectProductionHost(authUrl, "nequi.auth-url");
        if (timeout == null || timeout.isNegative() || timeout.isZero()) {
            throw invalid("nequi.timeout debe ser mayor que cero.");
        }
        if (paymentExpiryMinutes < 1) {
            throw invalid("nequi.payment-expiry-minutes debe ser mayor que cero.");
        }
    }

    private static void requireNonBlank(String value, String name) {
        if (value == null || value.isBlank()) {
            throw invalid("Falta la propiedad " + name + ".");
        }
    }

    private static void rejectProductionHost(String url, String name) {
        String host;
        try {
            host = URI.create(url.trim()).getHost();
        } catch (IllegalArgumentException e) {
            throw invalid(name + " no es una URL válida.");
        }
        if (host == null) {
            throw invalid(name + " no es una URL válida.");
        }
        if (PRODUCTION_HOSTS.contains(host.toLowerCase(Locale.ROOT))) {
            throw invalid(name + " apunta a un endpoint productivo; en sandbox no está permitido.");
        }
    }

    private static NequiNotAvailableException invalid(String message) {
        return new NequiNotAvailableException("NEQUI_CONFIG_INVALID", message);
    }

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public String getEnvironment() { return environment; }
    public void setEnvironment(String environment) { this.environment = environment; }
    public String getBaseUrl() { return baseUrl; }
    public void setBaseUrl(String baseUrl) { this.baseUrl = baseUrl; }
    public String getAuthUrl() { return authUrl; }
    public void setAuthUrl(String authUrl) { this.authUrl = authUrl; }
    public String getClientId() { return clientId; }
    public void setClientId(String clientId) { this.clientId = clientId; }
    public String getClientSecret() { return clientSecret; }
    public void setClientSecret(String clientSecret) { this.clientSecret = clientSecret; }
    public Duration getTimeout() { return timeout; }
    public void setTimeout(Duration timeout) { this.timeout = timeout; }
    public int getPaymentExpiryMinutes() { return paymentExpiryMinutes; }
    public void setPaymentExpiryMinutes(int paymentExpiryMinutes) { this.paymentExpiryMinutes = paymentExpiryMinutes; }
    public int getMinStatusCheckIntervalSeconds() { return minStatusCheckIntervalSeconds; }
    public void setMinStatusCheckIntervalSeconds(int value) { this.minStatusCheckIntervalSeconds = value; }
    public int getStuckCreationSeconds() { return stuckCreationSeconds; }
    public void setStuckCreationSeconds(int stuckCreationSeconds) { this.stuckCreationSeconds = stuckCreationSeconds; }
}
