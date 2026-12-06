package com.inventory.controller;

import com.inventory.dto.FacturacionConfigDto;
import com.inventory.dto.FacturacionConfigRequest;
import com.inventory.service.FacturacionConfigService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** Administración de la numeración y disponibilidad del módulo de facturación. */
@RestController
@RequestMapping("/api/facturacion/configuracion")
public class FacturacionConfigController {

    private final FacturacionConfigService service;

    public FacturacionConfigController(FacturacionConfigService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('config.billing.read')")
    public FacturacionConfigDto obtener() {
        return service.obtener();
    }

    @PutMapping
    @PreAuthorize("hasAuthority('config.billing.write')")
    public ResponseEntity<?> actualizar(@RequestBody FacturacionConfigRequest body, Authentication auth) {
        try {
            return ResponseEntity.ok(service.actualizar(body, auth != null ? auth.getName() : "system"));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }
}
