package com.inventory.controller;

import com.inventory.service.DocumentoGeneradorService;
import com.inventory.service.VentasService;
import com.inventory.dto.VentaDto;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@RestController
@PreAuthorize("hasAnyRole('ADMIN', 'TECNICO')")
@RequestMapping("/api/facturas")
public class FacturaController {

    private static final Logger log = LoggerFactory.getLogger(FacturaController.class);
    private final DocumentoGeneradorService documentoGeneradorService;
    private final VentasService ventasService;

    public FacturaController(DocumentoGeneradorService documentoGeneradorService,
                             VentasService ventasService) {
        this.documentoGeneradorService = documentoGeneradorService;
        this.ventasService = ventasService;
    }

    /**
     * Genera y descarga la factura PDF de una venta usando JasperReports.
     * ADMIN puede descargar cualquier venta; TECNICO solo las suyas.
     * El PDF se genera en memoria y no se almacena en disco.
     */
    @GetMapping("/pdf/{ventaId}")
    @PreAuthorize("hasAuthority('sales.invoice.pdf') and hasAnyRole('ADMIN', 'TECNICO')")
    public ResponseEntity<?> generarFactura(@PathVariable String ventaId, Authentication auth) {
        try {
            boolean isTecnico = auth.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("ROLE_TECNICO"));
            if (isTecnico) {
                VentaDto venta = ventasService.obtenerVentaPorId(ventaId);
                if (!auth.getName().equals(venta.getUsuarioUsername())) {
                    return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
                }
            }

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
    @PreAuthorize("hasAuthority('sales.invoice.pdf') and hasAnyRole('ADMIN', 'TECNICO')")
    public ResponseEntity<?> generarDocumentoBaseVenta(@PathVariable String ventaId, Authentication auth) {
        try {
            boolean isTecnico = auth.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("ROLE_TECNICO"));
            if (isTecnico) {
                VentaDto venta = ventasService.obtenerVentaPorId(ventaId);
                if (!auth.getName().equals(venta.getUsuarioUsername())) {
                    return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
                }
            }

            byte[] pdf = documentoGeneradorService.generarDocumentoVenta(ventaId);
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_PDF);
            headers.setContentDispositionFormData("attachment", "documento-venta-" + ventaId + ".pdf");
            headers.setContentLength(pdf.length);
            return new ResponseEntity<>(pdf, headers, HttpStatus.OK);
        } catch (Exception e) {
            log.error("Error al generar documento base de venta {}: {}", ventaId, e.getClass().getSimpleName());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
}
