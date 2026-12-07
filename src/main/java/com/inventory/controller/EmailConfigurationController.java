package com.inventory.controller;

import com.inventory.dto.EmailConfigurationDto;
import com.inventory.dto.EmailConfigurationRequest;
import com.inventory.service.EmailConfigurationService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/correo/configuracion")
public class EmailConfigurationController {

    private final EmailConfigurationService service;

    public EmailConfigurationController(EmailConfigurationService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('config.email.read')")
    public EmailConfigurationDto obtener() {
        return service.obtener();
    }

    @PutMapping
    @PreAuthorize("hasAuthority('config.email.write')")
    public ResponseEntity<?> guardar(@RequestBody EmailConfigurationRequest request) {
        try {
            return ResponseEntity.ok(service.guardar(request));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @PostMapping("/probar")
    @PreAuthorize("hasAuthority('config.email.write')")
    public ResponseEntity<?> probar(@RequestBody Map<String, String> body) {
        try {
            service.enviarPrueba(body == null ? null : body.get("email"));
            return ResponseEntity.ok(Map.of("message", "Correo de prueba enviado"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage() == null
                    ? "No se pudo enviar el correo de prueba" : e.getMessage()));
        }
    }
}