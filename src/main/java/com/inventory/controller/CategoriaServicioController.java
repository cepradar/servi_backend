package com.inventory.controller;

import com.inventory.model.CategoriaServicio;
import com.inventory.repository.CategoriaServicioRepository;
import com.inventory.repository.ServicioRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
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
@RequestMapping("/api/categorias-servicio")
public class CategoriaServicioController {

    private final CategoriaServicioRepository repository;
    private final ServicioRepository servicioRepository;

    public CategoriaServicioController(CategoriaServicioRepository repository,
                                        ServicioRepository servicioRepository) {
        this.repository = repository;
        this.servicioRepository = servicioRepository;
    }

    @GetMapping("/listar")
    @PreAuthorize("hasAnyAuthority('config.service-cat.read','services.read')")
    public List<CategoriaServicio> listarActivas() {
        return repository.findByActivoTrueOrderByNombreAsc();
    }

    @GetMapping("/listar-todas")
    @PreAuthorize("hasAuthority('config.service-cat.read')")
    public List<CategoriaServicio> listarTodas() {
        return repository.findAll().stream()
                .sorted((left, right) -> left.getNombre().compareToIgnoreCase(right.getNombre()))
                .toList();
    }

    @PostMapping
    @PreAuthorize("hasAuthority('config.service-cat.create')")
    public ResponseEntity<?> crear(@RequestBody CategoriaServicio dto) {
        String nombre = normalizarNombre(dto.getNombre());
        if (repository.findByNombreIgnoreCase(nombre).isPresent()) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "Ya existe una categoría con ese nombre."));
        }
        dto.setNombre(nombre);
        return ResponseEntity.ok(repository.save(dto));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('config.service-cat.update')")
    public ResponseEntity<?> actualizar(@PathVariable Long id, @RequestBody CategoriaServicio dto) {
        CategoriaServicio categoria = repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Categoría de servicio no encontrada."));
        String nombre = normalizarNombre(dto.getNombre());
        if (repository.existsByNombreIgnoreCaseAndIdNot(nombre, id)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "Ya existe una categoría con ese nombre."));
        }
        categoria.setNombre(nombre);
        categoria.setDescripcion(dto.getDescripcion());
        categoria.setActivo(dto.isActivo());
        CategoriaServicio saved = repository.save(categoria);
        return ResponseEntity.ok(saved);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('config.service-cat.delete')")
    public ResponseEntity<?> eliminar(@PathVariable Long id) {
        CategoriaServicio categoria = repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Categoría de servicio no encontrada."));
        if (!servicioRepository.findByCategoriaNombreIgnoreCase(categoria.getNombre()).isEmpty()) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "No se puede eliminar una categoría usada por servicios."));
        }
        try {
            repository.deleteById(id);
            return ResponseEntity.noContent().build();
        } catch (DataIntegrityViolationException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("message", "La categoría está asociada a otros registros."));
        }
    }

    private static String normalizarNombre(String nombre) {
        if (nombre == null || nombre.isBlank()) {
            throw new IllegalArgumentException("El nombre de la categoría es obligatorio.");
        }
        return nombre.trim().toUpperCase();
    }
}
