package com.inventory.controller;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// CategoryClient model/repository temporalmente no disponibles en este entorno.
// Para evitar fallos de arranque, devolvemos una lista vacía hasta restaurar el modelo.

@RestController
@RequestMapping("/api/client-categories")
public class CategoryClientController {

    @GetMapping("/listar")
    @PreAuthorize("hasAuthority('config.product-cat.read')")
    public ResponseEntity<List<Object>> listarCategoriasCliente() {
        return ResponseEntity.ok(java.util.Collections.emptyList());
    }
}
