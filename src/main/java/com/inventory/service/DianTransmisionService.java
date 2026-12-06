package com.inventory.service;

import com.inventory.config.DianProperties;
import com.inventory.model.Factura;
import com.inventory.model.FacturaLogDian;
import com.inventory.repository.FacturaLogDianRepository;
import com.inventory.repository.FacturaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.w3c.dom.Document;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Genera el XML UBL 2.1, lo firma y lo transmite al proveedor/DIAN registrando cada intento. */
@Service
public class DianTransmisionService {

    private static final Logger log = LoggerFactory.getLogger(DianTransmisionService.class);
    private static final Pattern TRACK = Pattern.compile("\"?trackId\"?\\s*[:=>]\\s*\"?([A-Za-z0-9-]+)", Pattern.CASE_INSENSITIVE);

    private final DianProperties dian;
    private final FacturacionElectronicaService facturacionService;
    private final UblXmlService ublService;
    private final XmlSignerService signer;
    private final FacturaRepository facturaRepository;
    private final FacturaLogDianRepository logRepository;

    public DianTransmisionService(DianProperties dian, FacturacionElectronicaService facturacionService,
                                  UblXmlService ublService, XmlSignerService signer,
                                  FacturaRepository facturaRepository, FacturaLogDianRepository logRepository) {
        this.dian = dian;
        this.facturacionService = facturacionService;
        this.ublService = ublService;
        this.signer = signer;
        this.facturaRepository = facturaRepository;
        this.logRepository = logRepository;
    }

    /** Devuelve el XML guardado; si no existe lo genera (y firma si hay certificado). */
    @Transactional
    public String obtenerXml(Long facturaId) throws Exception {
        Factura f = facturaRepository.findById(facturaId)
                .orElseThrow(() -> new RuntimeException("Factura no encontrada: " + facturaId));
        if (f.getXmlFirmado() == null || f.getXmlFirmado().isBlank()) {
            generarYGuardarXml(f);
        }
        return f.getXmlFirmado();
    }

    /** Intenta (re)transmitir la factura. Siempre deja un registro en factura_logs_dian. */
    @Transactional
    public Factura transmitir(Long facturaId) {
        Factura f = facturaRepository.findById(facturaId)
                .orElseThrow(() -> new RuntimeException("Factura no encontrada: " + facturaId));
        if ("APROBADA".equals(f.getEstadoDian())) {
            throw new IllegalStateException("La factura ya fue aprobada por la DIAN");
        }
        FacturaLogDian entry = new FacturaLogDian();
        entry.setFacturaId(f.getId());
        entry.setIntentos((int) logRepository.countByFacturaId(f.getId()) + 1);
        entry.setFechaIntento(LocalDateTime.now());

        try {
            generarYGuardarXml(f);
            entry.setPeticionEnviada(f.getXmlFirmado());
            if (dian.getEnvioUrl() == null || dian.getEnvioUrl().isBlank()) {
                entry.setResultado("SIN_PROVEEDOR");
                entry.setRespuestaRecibida("No hay proveedor tecnológico configurado (app.dian.envio-url)");
                f.setEstadoDian("ERROR_DIAN");
                f.setMensajeDian(entry.getRespuestaRecibida());
            } else {
                enviar(f, entry);
            }
        } catch (Exception e) {
            log.error("Error transmitiendo factura {}", f.getConsecutivoDian(), e);
            entry.setResultado("ERROR");
            entry.setRespuestaRecibida(e.getClass().getSimpleName() + ": " + e.getMessage());
            f.setEstadoDian("ERROR_DIAN");
            f.setMensajeDian(entry.getRespuestaRecibida());
        }
        logRepository.save(entry);
        return facturaRepository.save(f);
    }

    @Transactional(readOnly = true)
    public List<FacturaLogDian> logs(Long facturaId) {
        return logRepository.findByFacturaIdOrderByFechaIntentoDesc(facturaId);
    }

    private void enviar(Factura f, FacturaLogDian entry) throws Exception {
        HttpRequest.Builder rb = HttpRequest.newBuilder(URI.create(dian.getEnvioUrl()))
                .timeout(Duration.ofSeconds(45))
                .header("Content-Type", "application/xml; charset=UTF-8")
                .header("X-Ambiente", dian.getAmbiente())
                .POST(HttpRequest.BodyPublishers.ofString(f.getXmlFirmado()));
        if (dian.getEnvioToken() != null && !dian.getEnvioToken().isBlank()) {
            rb.header("Authorization", "Bearer " + dian.getEnvioToken());
        }
        HttpResponse<String> resp = HttpClient.newHttpClient().send(rb.build(), HttpResponse.BodyHandlers.ofString());
        String body = resp.body() == null ? "" : resp.body();
        registrarRespuesta(resp.statusCode(), body, f, entry);
    }

    static void registrarRespuesta(int status, String body, Factura f, FacturaLogDian entry) {
        entry.setRespuestaRecibida("HTTP " + status + "\n" + body);
        f.setFechaEnvioDian(LocalDateTime.now());
        f.setMensajeDian(body.length() > 2000 ? body.substring(0, 2000) : body);
        Matcher m = TRACK.matcher(body);
        if (m.find()) f.setTrackId(m.group(1));

        if (status / 100 == 2) {
            f.setEstadoDian("ENVIADA");
            entry.setResultado("SIN_VALIDAR");
        } else {
            f.setEstadoDian("ERROR_DIAN");
            entry.setResultado("ERROR");
        }
    }

    private void generarYGuardarXml(Factura f) throws Exception {
        if (f.getCufe() == null || f.getCufe().isBlank()) {
            throw new IllegalStateException("No se puede generar XML DIAN: el documento interno no tiene CUFE verificable.");
        }
        Document doc = ublService.construir(facturacionService.cargarContexto(f));
        boolean firmado = false;
        if (signer.certificadoConfigurado()) {
            signer.firmar(doc);
            firmado = true;
        }
        f.setXmlFirmado(ublService.aTexto(doc));
        f.setXmlFirmadoOk(firmado);
        facturaRepository.save(f);
    }
}
