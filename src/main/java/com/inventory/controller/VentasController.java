package com.inventory.controller;

import com.inventory.dto.VentaDto;
import com.inventory.dto.VentaRegistroDto;
import com.inventory.dto.CheckoutRequest;
import com.inventory.dto.CheckoutResponseDto;
import com.inventory.dto.ConfirmarPagoVentaRequest;
import com.inventory.exception.CheckoutPriceChangedException;
import com.inventory.service.CierreFacturacionService;
import com.inventory.service.VentasService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/ventas")
public class VentasController {

    @Autowired
    private VentasService ventasService;

    @Autowired
    private CierreFacturacionService cierreFacturacionService;

    @PostMapping("/checkout")
    @PreAuthorize("hasAuthority('ecommerce.read')")
    public ResponseEntity<?> checkout(@Valid @RequestBody CheckoutRequest request, Authentication auth) {
        try {
            return ResponseEntity.status(org.springframework.http.HttpStatus.CREATED)
                    .body(ventasService.registrarCheckout(request, auth.getName()));
        } catch (CheckoutPriceChangedException e) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.CONFLICT)
                    .body(Map.of("code", "PRICE_CHANGED", "message", e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.CONFLICT)
                    .body(Map.of("message", e.getMessage()));
        }
    }

    @GetMapping("/mis-compras")
    @PreAuthorize("hasAuthority('ecommerce.read')")
    public ResponseEntity<?> obtenerComprasPropias(Authentication auth) {
        try {
            return ResponseEntity.ok(ventasService.obtenerComprasCliente(auth.getName()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.CONFLICT)
                    .body(Map.of("message", e.getMessage()));
        }
    }

    /**
     * Registra una nueva venta. ADMIN puede registrar cualquier venta;
     * TECNICO sólo puede registrar ventas sobre órdenes que tiene asignadas.
     */
    @PostMapping("/registrar")
    @PreAuthorize("hasAuthority('sales.create')")
    public ResponseEntity<VentaDto> registrarVenta(@RequestBody VentaRegistroDto registroDto, Authentication auth) {
        // Username siempre se toma del JWT — nunca del cuerpo de la petición
        registroDto.setUsuarioUsername(auth.getName());
        boolean isTecnico = auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_TECNICO"));
        if (isTecnico && registroDto.getOrdenDeServicioId() != null) {
            ventasService.validarAccesoOrdenParaVenta(registroDto.getOrdenDeServicioId(), auth.getName());
        }
        VentaDto venta = ventasService.registrarVenta(registroDto);
        if (venta.getOrdenDeServicioId() == null && "PAGADA".equals(venta.getEstado())) {
            cierreFacturacionService.cerrarVenta(venta.getId(), registroDto.isEmitirFacturaElectronica());
            venta = ventasService.obtenerVentaPorId(venta.getId());
        }
        return ResponseEntity.ok(venta);
    }

    @PostMapping("/orden/{ordenId}/agregar-detalles")
    @PreAuthorize("hasAuthority('sales.create')")
    public ResponseEntity<VentaDto> agregarDetallesDesdeOrden(@PathVariable String ordenId,
                                                               @RequestBody VentaRegistroDto registroDto,
                                                               Authentication auth) {
        registroDto.setUsuarioUsername(auth.getName());
        registroDto.setOrdenDeServicioId(ordenId);
        if (auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_TECNICO"))) {
            ventasService.validarAccesoOrdenParaVenta(ordenId, auth.getName());
        }
        return ResponseEntity.ok(ventasService.registrarVenta(registroDto));
    }

    @PostMapping("/{ventaId}/anular")
    @PreAuthorize("hasAuthority('sales.delete')")
    public ResponseEntity<?> anularVenta(@PathVariable String ventaId, Authentication auth) {
        try {
            return ResponseEntity.ok(ventasService.anularVenta(ventaId, auth.getName()));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @PostMapping("/{ventaId}/pagar")
    @PreAuthorize("hasAuthority('sales.create')")
    public ResponseEntity<?> pagarVenta(@PathVariable String ventaId,
                                        @Valid @RequestBody ConfirmarPagoVentaRequest request) {
        try {
            VentaDto venta = ventasService.pagarVenta(ventaId, request.getFormaPago());
            if (venta.getOrdenDeServicioId() == null) {
                cierreFacturacionService.cerrarVenta(ventaId, request.isEmitirFacturaElectronica());
                venta = ventasService.obtenerVentaPorId(ventaId);
            }
            return ResponseEntity.ok(venta);
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.status(409).body(Map.of("message", e.getMessage()));
        }
    }

    /**
     * Lista ventas. ADMIN ve todas; TECNICO solo ve las ventas que registró él.
     */
    @GetMapping("/listar")
    @PreAuthorize("hasAuthority('sales.read')")
    public ResponseEntity<List<VentaDto>> obtenerTodasVentas(Authentication auth) {
        boolean isTecnico = auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_TECNICO"));
        List<VentaDto> ventas = isTecnico
                ? ventasService.obtenerVentasUsuario(auth.getName())
                : ventasService.obtenerTodasVentas();
        return ResponseEntity.ok(ventas);
    }

    @GetMapping("/form-data")
    @PreAuthorize("hasAuthority('sales.read')")
    public ResponseEntity<java.util.Map<String, Object>> formData() {
        return ResponseEntity.ok(ventasService.listarFormData());
    }

    /**
     * Obtiene ventas de un producto específico
     */
    @GetMapping("/producto/{productId}")
    @PreAuthorize("hasAuthority('sales.read')")
    public ResponseEntity<List<VentaDto>> obtenerVentasProducto(@PathVariable String productId, Authentication auth) {
        List<VentaDto> ventas = esTecnico(auth)
                ? ventasService.obtenerVentasProductoUsuario(productId, auth.getName())
                : ventasService.obtenerVentasProducto(productId);
        return ResponseEntity.ok(ventas);
    }

    /**
     * Ventas por usuario. TECNICO solo puede consultar sus propias ventas.
     */
    @GetMapping("/usuario/{usuarioUsername}")
    @PreAuthorize("hasAuthority('sales.read')")
    public ResponseEntity<List<VentaDto>> obtenerVentasUsuario(@PathVariable String usuarioUsername,
            Authentication auth) {
        boolean isTecnico = auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_TECNICO"));
        // TECNICO solo puede consultar sus propias ventas
        String usernameEfectivo = isTecnico ? auth.getName() : usuarioUsername;
        List<VentaDto> ventas = ventasService.obtenerVentasUsuario(usernameEfectivo);
        return ResponseEntity.ok(ventas);
    }

    /**
     * Obtiene ventas en un rango de fechas
     */
    @GetMapping("/rango")
    @PreAuthorize("hasAuthority('sales.read')")
    public ResponseEntity<List<VentaDto>> obtenerVentasEnRango(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime fechaInicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime fechaFin,
            Authentication auth) {
        List<VentaDto> ventas = esTecnico(auth)
                ? ventasService.obtenerVentasEnRangoUsuario(fechaInicio, fechaFin, auth.getName())
                : ventasService.obtenerVentasEnRango(fechaInicio, fechaFin);
        return ResponseEntity.ok(ventas);
    }

    /**
     * Obtiene ventas por nombre de comprador
     */
    @GetMapping("/comprador/{nombreComprador}")
    @PreAuthorize("hasAuthority('sales.read')")
    public ResponseEntity<List<VentaDto>> obtenerVentasPorComprador(@PathVariable String nombreComprador, Authentication auth) {
        List<VentaDto> ventas = esTecnico(auth)
                ? ventasService.obtenerVentasPorCompradorUsuario(nombreComprador, auth.getName())
                : ventasService.obtenerVentasPorComprador(nombreComprador);
        return ResponseEntity.ok(ventas);
    }

    /**
     * Obtiene una venta por ID. TECNICO solo puede ver ventas propias.
     */
    @GetMapping("/{ventaId}")
    @PreAuthorize("hasAuthority('sales.read')")
    public ResponseEntity<VentaDto> obtenerVentaPorId(@PathVariable String ventaId, Authentication auth) {
        VentaDto venta = ventasService.obtenerVentaPorId(ventaId);
        boolean isTecnico = auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_TECNICO"));
        if (isTecnico && !venta.getUsuarioUsername().equals(auth.getName())) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "No tienes permiso para ver esta venta");
        }
        return ResponseEntity.ok(venta);
    }

    /**
     * Obtiene el total de ventas en un rango de fechas
     */
    @GetMapping("/total/rango")
    @PreAuthorize("hasAuthority('sales.read')")
    public ResponseEntity<Map<String, BigDecimal>> obtenerTotalVentasEnRango(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime fechaInicio,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime fechaFin,
            Authentication auth) {
        BigDecimal total = esTecnico(auth)
                ? ventasService.obtenerTotalVentasEnRangoUsuario(fechaInicio, fechaFin, auth.getName())
                : ventasService.obtenerTotalVentasEnRango(fechaInicio, fechaFin);
        Map<String, BigDecimal> response = new HashMap<>();
        response.put("total", total);
        return ResponseEntity.ok(response);
    }

    private boolean esTecnico(Authentication auth) {
        return auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_TECNICO"));
    }

    /**
     * Ventas asociadas a una orden de servicio.
     * 
     * REGLAS:
     * - ADMIN puede consultar cualquier orden
     * - TECNICO solo puede consultar órdenes asignadas a él
     */
    @GetMapping("/orden/{ordenId}")
    @PreAuthorize("hasAuthority('sales.read')")
    public ResponseEntity<List<VentaDto>> obtenerVentasPorOrden(
            @PathVariable String ordenId,
            Authentication auth) {

        boolean isTecnico = auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_TECNICO"));

        // Validar acceso únicamente para técnicos
        if (isTecnico) {
            ventasService.validarAccesoOrdenParaVenta(ordenId, auth.getName());
        }

        List<VentaDto> ventas = ventasService.obtenerVentasPorOrden(ordenId);

        return ResponseEntity.ok(ventas);
    }
}
