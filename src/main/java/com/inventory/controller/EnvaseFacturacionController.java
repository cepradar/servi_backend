package com.inventory.controller;

import com.inventory.dto.EnvaseFacturacionDto;
import com.inventory.service.EnvaseFacturacionService;
import com.inventory.service.EnvaseFacturacionSecurityService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/envases-facturacion")
public class EnvaseFacturacionController {

    private final EnvaseFacturacionService service;
    private final EnvaseFacturacionSecurityService security;

    public EnvaseFacturacionController(EnvaseFacturacionService service,
                                       EnvaseFacturacionSecurityService security) {
        this.service = service;
        this.security = security;
    }

    @GetMapping
    public List<EnvaseFacturacionDto> listar(Authentication authentication) {
        security.require(authentication, "config.billing.read");
        return service.listar();
    }

    @GetMapping("/selector-sedes")
    public List<Map<String, Object>> listarParaSedes(Authentication authentication) {
        security.require(authentication, "config.company.write");
        return service.listar().stream()
                .map(envase -> Map.<String, Object>of(
                        "id", envase.id(),
                        "nombre", envase.nombre(),
                        "prefijo", envase.prefijo(),
                        "activo", envase.activo(),
                        "habilitado", envase.habilitado()))
                .toList();
    }

    @GetMapping("/{id}")
    public EnvaseFacturacionDto obtener(@PathVariable Long id, Authentication authentication) {
        security.require(authentication, "config.billing.read");
        return service.obtener(id);
    }

    @GetMapping("/sede/{codigoSede}/politica")
    public EnvaseFacturacionService.PoliticaFacturacion politica(@PathVariable String codigoSede,
                                                                 Authentication authentication) {
        if (authentication == null) throw new IllegalStateException("Autenticación requerida.");
        return service.politicaParaSede(codigoSede);
    }

    @PostMapping
    public ResponseEntity<EnvaseFacturacionDto> crear(@RequestBody EnvaseFacturacionDto dto,
                                                       Authentication authentication) {
        security.require(authentication, "config.billing.write");
        return ResponseEntity.status(HttpStatus.CREATED).body(service.guardar(null, dto));
    }

    @PutMapping("/{id}")
    public EnvaseFacturacionDto actualizar(@PathVariable Long id, @RequestBody EnvaseFacturacionDto dto,
                                           Authentication authentication) {
        security.require(authentication, "config.billing.write");
        return service.guardar(id, dto);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> eliminar(@PathVariable Long id, Authentication authentication) {
        security.require(authentication, "config.billing.write");
        service.eliminar(id);
        return ResponseEntity.ok(Map.of("message", "Envase facturador eliminado."));
    }
}
