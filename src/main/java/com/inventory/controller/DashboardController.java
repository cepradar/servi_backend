package com.inventory.controller;

import com.inventory.model.DashboardConfig;
import com.inventory.service.DashboardService;
import com.inventory.service.UsuarioService;
import com.inventory.dto.UserDto;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.Authentication;

import java.util.Map;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    @Autowired private DashboardService dashboardService;
    @Autowired private UsuarioService usuarioService;

    @GetMapping("")
    public ResponseEntity<?> getDashboard(Authentication authentication) {
        if (authentication == null || authentication.getName() == null) {
            return ResponseEntity.status(401).body(Map.of("error", "No authenticated user"));
        }
        java.util.Optional<UserDto> user = usuarioService.findByUsername(authentication.getName());
        String role = user.map(u -> u.getRole()).orElse("USER");
        return ResponseEntity.ok(dashboardService.getDashboardForRole(role, authentication.getName()));
    }

    @GetMapping("/config")
    public ResponseEntity<?> getConfig(Authentication authentication) {
        String role = "USER";
        if (authentication != null && authentication.getName() != null) {
            role = usuarioService.findByUsername(authentication.getName()).map(u -> u.getRole()).orElse("USER");
        }
        return ResponseEntity.ok(dashboardService.getConfigForRole(role));
    }

    @GetMapping("/config/{role}")
    public ResponseEntity<?> getConfigForRole(@PathVariable String role) {
        return ResponseEntity.ok(dashboardService.getConfigForRole(role));
    }

    @PutMapping("/config/{role}")
    public ResponseEntity<?> setConfig(@PathVariable String role, @RequestBody Map<String,String> body, Authentication authentication) {
        // only ADMIN can change config
        java.util.Optional<UserDto> user = authentication != null ? usuarioService.findByUsername(authentication.getName()) : java.util.Optional.<UserDto>empty();
        if (user.isEmpty() || !"ADMIN".equalsIgnoreCase(user.get().getRole())) {
            return ResponseEntity.status(403).body(Map.of("error", "Only ADMIN can update dashboard config"));
        }
        String startScreen = body.getOrDefault("startScreen", "DASHBOARD");
        String configJson = body.getOrDefault("configJson", null);
        DashboardConfig cfg = new DashboardConfig(role, startScreen, configJson);
        var saved = dashboardService.saveConfig(cfg);
        return ResponseEntity.ok(Map.of("message", "Config saved", "role", saved.getRole(), "startScreen", saved.getStartScreen()));
    }
}
