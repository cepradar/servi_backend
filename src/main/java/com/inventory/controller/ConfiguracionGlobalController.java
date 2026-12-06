package com.inventory.controller;

import com.inventory.model.ConfiguracionGlobal;
import com.inventory.repository.ConfiguracionGlobalRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/configuracion-global")
public class ConfiguracionGlobalController {

    private static final String CLAVE_PROTEGIDA = "facturacion.";

    @Autowired
    private ConfiguracionGlobalRepository configuracionGlobalRepository;

    @GetMapping("/listar")
    @PreAuthorize("hasAuthority('config.global.read')")
    public ResponseEntity<List<ConfiguracionGlobal>> listar() {
        return ResponseEntity.ok(configuracionGlobalRepository.findAll());
    }

    @GetMapping("/{clave}")
    @PreAuthorize("hasAuthority('config.global.read')")
    public ResponseEntity<ConfiguracionGlobal> obtener(@PathVariable String clave) {
        return configuracionGlobalRepository.findById(clave)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PutMapping("/{clave}")
    @PreAuthorize("hasAuthority('config.global.update')")
    public ResponseEntity<ConfiguracionGlobal> actualizar(
            @PathVariable String clave,
            @RequestBody Map<String, String> body,
            Authentication auth) {

        String nuevoValor = body.get("valor");
        if (nuevoValor == null || clave.startsWith(CLAVE_PROTEGIDA)) {
            return ResponseEntity.badRequest().build();
        }

        ConfiguracionGlobal config = configuracionGlobalRepository.findById(clave)
                .orElse(new ConfiguracionGlobal(clave, nuevoValor, body.getOrDefault("descripcion", null)));

        config.setValor(nuevoValor);
        if (body.containsKey("descripcion")) config.setDescripcion(body.get("descripcion"));
        if (auth != null) config.setModificadoPor(auth.getName());

        return ResponseEntity.ok(configuracionGlobalRepository.save(config));
    }

    @PostMapping("/crear")
    @PreAuthorize("hasAuthority('config.global.create')")
    public ResponseEntity<ConfiguracionGlobal> crear(@RequestBody ConfiguracionGlobal dto, Authentication auth) {
        if (dto.getClave() == null || dto.getClave().isBlank() || dto.getClave().startsWith(CLAVE_PROTEGIDA)) {
            return ResponseEntity.badRequest().build();
        }
        if (auth != null) dto.setModificadoPor(auth.getName());
        return ResponseEntity.ok(configuracionGlobalRepository.save(dto));
    }

    @DeleteMapping("/{clave}")
    @PreAuthorize("hasAuthority('config.global.delete')")
    public ResponseEntity<Void> eliminar(@PathVariable String clave) {
        if (clave.startsWith(CLAVE_PROTEGIDA)) {
            return ResponseEntity.badRequest().build();
        }
        if (!configuracionGlobalRepository.existsById(clave)) {
            return ResponseEntity.notFound().build();
        }
        configuracionGlobalRepository.deleteById(clave);
        return ResponseEntity.ok().build();
    }
}
