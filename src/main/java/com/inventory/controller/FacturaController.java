package com.inventory.controller;

import com.inventory.service.DocumentoGeneradorService;
import com.inventory.service.VentasService;
import com.inventory.service.EmailDeliveryService;
import com.inventory.dto.VentaDto;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@RestController
@RequestMapping("/api/facturas")
public class FacturaController {

    private static final Logger log = LoggerFactory.getLogger(FacturaController.class);
    private final DocumentoGeneradorService documentoGeneradorService;
    private final VentasService ventasService;
    private final EmailDeliveryService emailDelivery;

    public FacturaController(DocumentoGeneradorService documentoGeneradorService,
                             VentasService ventasService, EmailDeliveryService emailDelivery) {
        this.documentoGeneradorService = documentoGeneradorService;
        this.ventasService = ventasService;
        this.emailDelivery = emailDelivery;
    }

    /**
     * Genera y descarga la factura PDF de una venta usando JasperReports.
    * Cualquier usuario con permiso PDF de ventas puede imprimirlas, sin importar quién las registró.
     * El PDF se genera en memoria y no se almacena en disco.
     */
    @GetMapping("/pdf/{ventaId}")
    @PreAuthorize("hasAuthority('sales.invoice.pdf')")
    public ResponseEntity<?> generarFactura(@PathVariable String ventaId) {
        try {
            byte[] pdf = documentoGeneradorService.generarFactura(ventaId);
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_PDF);
            headers.setContentDispositionFormData("attachment", "factura-" + ventaId + ".pdf");
            headers.setContentLength(pdf.length);
            return new ResponseEntity<>(pdf, headers, HttpStatus.OK);
        } catch (com.inventory.service.FacturacionDeshabilitadaException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(java.util.Map.of("message", e.getMessage()));
        } catch (IllegalStateException e) {
            log.warn("No se pudo generar el documento de venta {}: {}", ventaId, e.getMessage());
            return ResponseEntity.status(HttpStatus.CONFLICT).body(java.util.Map.of("message", e.getMessage()));
        } catch (Exception e) {
            log.error("Error al generar documento de venta {}: {}", ventaId, e.getClass().getSimpleName());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @GetMapping("/documento-base/{ventaId}")
    @PreAuthorize("hasAuthority('sales.invoice.pdf')")
    public ResponseEntity<?> generarDocumentoBaseVenta(@PathVariable String ventaId) {
        try {
            byte[] pdf = documentoGeneradorService.generarDocumentoVenta(ventaId);
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_PDF);
            headers.setContentDispositionFormData("attachment", "documento-venta-" + ventaId + ".pdf");
            headers.setContentLength(pdf.length);
            return new ResponseEntity<>(pdf, headers, HttpStatus.OK);
        } catch (Exception e) {
            log.error("Error al generar documento base de venta {}", ventaId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @PostMapping("/documento-base/{ventaId}/enviar-correo")
    @PreAuthorize("hasAuthority('sales.invoice.pdf') and hasAnyRole('ADMIN', 'TECNICO')")
    public ResponseEntity<?> enviarDocumentoBaseVenta(@PathVariable String ventaId,
                                                       @RequestBody(required = false) Map<String, String> body,
                                                       Authentication auth) {
        try {
            VentaDto venta = ventasService.obtenerVentaPorId(ventaId);
            boolean isTecnico = auth.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("ROLE_TECNICO"));
            if (isTecnico && !auth.getName().equals(venta.getUsuarioUsername())) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
            }
            String destination = body == null || body.get("email") == null || body.get("email").isBlank()
                    ? venta.getEmailComprador() : body.get("email");
            byte[] pdf = documentoGeneradorService.generarDocumentoVenta(ventaId);
            String sentTo = emailDelivery.enviarAdjunto(destination, "Documento de venta " + ventaId,
                    "Adjuntamos el documento de su venta " + ventaId + ".", "documento-venta-" + ventaId + ".pdf", pdf);
            return ResponseEntity.ok(Map.of("message", "Documento enviado a " + sentTo));
        } catch (org.springframework.security.access.AccessDeniedException e) {
            throw e;
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage() == null
                    ? "No se pudo enviar el documento de venta" : e.getMessage()));
        }
    }
}
