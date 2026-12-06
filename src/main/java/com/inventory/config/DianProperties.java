package com.inventory.config;

import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/** Parámetros de la resolución de facturación electrónica DIAN y de impuestos (ver application.properties). */
@Component
@Getter
public class DianProperties {

    @Value("${app.dian.prefijo:FE}")
    private String prefijo;

    @Value("${app.dian.resolucion-numero:18760000000000}")
    private String resolucionNumero;

    @Value("${app.dian.resolucion-fecha:01/01/2026}")
    private String resolucionFecha;

    @Value("${app.dian.rango-desde:1}")
    private long rangoDesde;

    @Value("${app.dian.rango-hasta:10000}")
    private long rangoHasta;

    @Value("${app.dian.vigencia-meses:12}")
    private int vigenciaMeses;

    @Value("${app.dian.clave-tecnica:}")
    private String claveTecnica;

    /** 1 = producción, 2 = habilitación/pruebas. */
    @Value("${app.dian.ambiente:2}")
    private String ambiente;

    @Value("${app.dian.responsabilidad:No Responsable de IVA}")
    private String responsabilidad;

    /** IVA aplicado a la mano de obra (0 si el emisor no es responsable de IVA). */
    @Value("${app.facturacion.iva-servicio:0}")
    private BigDecimal ivaServicio;

    /** Ruta al certificado .p12 del emisor (vacío = XML sin firmar). */
    @Value("${app.dian.certificado-path:}")
    private String certificadoPath;

    @Value("${app.dian.certificado-password:}")
    private String certificadoPassword;

    /** Endpoint REST del proveedor tecnológico / DIAN (vacío = no se transmite). */
    @Value("${app.dian.envio-url:}")
    private String envioUrl;

    @Value("${app.dian.envio-token:}")
    private String envioToken;

    @Value("${app.dian.software-id:}")
    private String softwareId;
}
