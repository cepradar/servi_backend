package com.inventory.controller;

import com.inventory.dto.AuditoriaDto;
import com.inventory.service.AuditoriaService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/auditoria")
public class AuditoriaController {

    @Autowired
    private AuditoriaService auditoriaService;

    /**
     * Obtiene todos los movimientos de productos
     */
    @GetMapping("/movimientos")
    @PreAuthorize("hasAnyAuthority('audit.read','auditoria.read')")
    public ResponseEntity<List<AuditoriaDto>> obtenerTodosMovimientos() {
        List<AuditoriaDto> movimientos = auditoriaService.obtenerTodosMovimientos();
        return ResponseEntity.ok(movimientos);
    }

    /**
     * Obtiene movimientos de un producto específico
     */
    @GetMapping("/producto/{productId}")
    @PreAuthorize("hasAnyAuthority('audit.read','auditoria.read')")
    public ResponseEntity<List<AuditoriaDto>> obtenerMovimientosProducto(@PathVariable String productId) {
        List<AuditoriaDto> movimientos = auditoriaService.obtenerMovimientosProducto(productId);
        return ResponseEntity.ok(movimientos);
    }

    /**
     * Obtiene movimientos realizados por un usuario
     */
    @GetMapping("/usuario/{usuarioUsername}")
    @PreAuthorize("hasAnyAuthority('audit.read','auditoria.read')")
    public ResponseEntity<List<AuditoriaDto>> obtenerMovimientosUsuario(@PathVariable String usuarioUsername) {
        List<AuditoriaDto> movimientos = auditoriaService.obtenerMovimientosUsuario(usuarioUsername);
        return ResponseEntity.ok(movimientos);
    }

    /**
     * Obtiene movimientos por tipo (INGRESO o SALIDA)
     */
    @GetMapping("/tipo/{tipo}")
    @PreAuthorize("hasAnyAuthority('audit.read','auditoria.read')")
    public ResponseEntity<List<AuditoriaDto>> obtenerMovimientosPorTipo(@PathVariable String tipo) {
        List<AuditoriaDto> movimientos = auditoriaService.obtenerMovimientosPorTipo(tipo);
        return ResponseEntity.ok(movimientos);
    }

    /**
     * Obtiene movimientos en un rango de fechas
     */
    @GetMapping("/rango")
    @PreAuthorize("hasAnyAuthority('audit.read','auditoria.read')")
    public ResponseEntity<List<AuditoriaDto>> obtenerMovimientosEnRango(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime fechaInicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime fechaFin) {
        List<AuditoriaDto> movimientos = auditoriaService.obtenerMovimientosEnRango(fechaInicio, fechaFin);
        return ResponseEntity.ok(movimientos);
    }

    /**
     * Obtiene un movimiento por ID
     */
    @GetMapping("/{movimientoId}")
    @PreAuthorize("hasAnyAuthority('audit.read','auditoria.read')")
    public ResponseEntity<AuditoriaDto> obtenerMovimientoPorId(@PathVariable Long movimientoId) {
        AuditoriaDto movimiento = auditoriaService.obtenerMovimientoPorId(movimientoId);
        return ResponseEntity.ok(movimiento);
    }

    /**
     * Obtiene eventos por categoría (INVENTARIO, VENTAS, SERVICIOS, etc.)
     */
    @GetMapping("/categoria/{categoria}")
    @PreAuthorize("hasAnyAuthority('audit.read','auditoria.read')")
    public ResponseEntity<List<AuditoriaDto>> obtenerPorCategoria(@PathVariable String categoria) {
        List<AuditoriaDto> movimientos = auditoriaService.obtenerMovimientosEnCategoria(categoria);
        return ResponseEntity.ok(movimientos);
    }

    /**
     * Obtiene todo lo relacionado con órdenes de servicio.
     */
    @GetMapping("/ordenes")
    @PreAuthorize("hasAnyAuthority('audit.read','auditoria.read')")
    public ResponseEntity<List<AuditoriaDto>> obtenerMovimientosOrdenes() {
        List<AuditoriaDto> movimientos = auditoriaService.obtenerMovimientosOrdenes();
        return ResponseEntity.ok(movimientos);
    }

    /**
     * Registra un nuevo movimiento de producto (uso interno)
     * Permite a usuarios autenticados registrar sus propias acciones
     */
    @PostMapping("/registrar")
    @PreAuthorize("hasAnyRole('ADMIN', 'TECNICO')")
    public ResponseEntity<AuditoriaDto> registrarMovimiento(
            @RequestParam String productId,
            @RequestParam(required = false) Integer cantidad,
            @RequestParam(required = false) Integer cantidadInicial,
            @RequestParam(required = false) Integer cantidadFinal,
            @RequestParam(required = false) java.math.BigDecimal precioInicial,
            @RequestParam(required = false) java.math.BigDecimal precioFinal,
            @RequestParam String tipo,
            @RequestParam String descripcion,
            @RequestParam(required = false) String usuarioUsername,
            Authentication authentication,
            @RequestParam(required = false) String referencia) {
        Integer cantidadInicialFinal = cantidadInicial != null ? cantidadInicial : cantidad;
        Integer cantidadFinalFinal = cantidadFinal != null ? cantidadFinal : cantidadInicialFinal;

        AuditoriaDto movimiento = auditoriaService.registrarMovimiento(
                productId,
                cantidadInicialFinal,
                cantidadFinalFinal,
                precioInicial,
                precioFinal,
                tipo,
                descripcion,
                authentication.getName(),
                referencia
        );
        return ResponseEntity.ok(movimiento);
    }
}
