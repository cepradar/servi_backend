package com.inventory.controller;

import com.inventory.dto.EmailScheduledTaskDto;
import com.inventory.dto.EmailScheduledTaskRequest;
import com.inventory.service.EmailTaskScheduler;
import com.inventory.service.EmailScheduledTaskService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/correo/tareas")
public class EmailScheduledTaskController {

    private final EmailScheduledTaskService service;
    private final EmailTaskScheduler scheduler;

    public EmailScheduledTaskController(EmailScheduledTaskService service, EmailTaskScheduler scheduler) {
        this.service = service;
        this.scheduler = scheduler;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('config.email.read')")
    public List<EmailScheduledTaskDto> listar() {
        return service.listar();
    }

    @PostMapping
    @PreAuthorize("hasAuthority('config.email.write')")
    public ResponseEntity<?> crear(@RequestBody EmailScheduledTaskRequest request) {
        return save(() -> service.crear(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('config.email.write')")
    public ResponseEntity<?> actualizar(@PathVariable Long id, @RequestBody EmailScheduledTaskRequest request) {
        return save(() -> service.actualizar(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('config.email.write')")
    public ResponseEntity<?> eliminar(@PathVariable Long id) {
        try {
            service.eliminar(id);
            return ResponseEntity.noContent().build();
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @PostMapping("/{id}/ejecutar")
    @PreAuthorize("hasAuthority('config.email.write')")
    public ResponseEntity<?> ejecutar(@PathVariable Long id) {
        try {
            scheduler.ejecutarAhora(id);
            return ResponseEntity.accepted().body(Map.of("message", "La tarea fue ejecutada"));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    private ResponseEntity<?> save(java.util.function.Supplier<EmailScheduledTaskDto> action) {
        try {
            return ResponseEntity.ok(action.get());
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }
}