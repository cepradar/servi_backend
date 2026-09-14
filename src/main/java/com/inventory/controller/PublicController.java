package com.inventory.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/public")
public class PublicController {

    /**
     * Endpoint público usado por el landing page/front-end para comprobar disponibilidad
     * y evitar redirecciones a login cuando no existe token.
     */
    @GetMapping("/landing")
    public ResponseEntity<Map<String, String>> landing() {
        return ResponseEntity.ok(Map.of("status", "ok", "message", "public landing"));
    }
}
