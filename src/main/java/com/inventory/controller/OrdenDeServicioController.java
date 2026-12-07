package com.inventory.controller;

import com.inventory.dto.OrdenDeServicioDto;
import com.inventory.service.CierreFacturacionService;
import com.inventory.service.DocumentoGeneradorService;
import com.inventory.service.EmailDeliveryService;
import com.inventory.service.OrdenDeServicioService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;

import java.util.List;
import java.util.Map;
import java.util.Objects;

@RestController
@RequestMapping("/api/servicios-reparacion")
public class OrdenDeServicioController {

    private static final Logger log = LoggerFactory.getLogger(OrdenDeServicioController.class);

    @Autowired
    private OrdenDeServicioService service;

    @Autowired
    private DocumentoGeneradorService documentoGeneradorService;

    @Autowired
    private CierreFacturacionService cierreFacturacionService;

    @Autowired
    private EmailDeliveryService emailDeliveryService;

    @PostMapping("/registrar")
    @PreAuthorize("hasAuthority('orders.create')")
    public ResponseEntity<?> registrar(@RequestBody OrdenDeServicioDto dto, Authentication auth) {
        try {
            log.info("Recibiendo solicitud de registro de servicio");
            OrdenDeServicioDto created = service.registrarServicio(dto, auth.getName());
            log.info("Servicio registrado exitosamente con ID: {}", created.getId());
            return ResponseEntity.ok(created);
        } catch (Exception e) {
            log.error("Error al registrar servicio: ", e);
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Error: " + e.getMessage());
        }
    }

    private boolean isAdmin(Authentication auth) {
        return auth.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN"));
    }

    private List<OrdenDeServicioDto> ordenesVisiblesPara(List<OrdenDeServicioDto> ordenes,
                                                          Authentication auth) {
        if (isAdmin(auth)) {
            return ordenes;
        }
        return ordenes.stream()
                .filter(orden -> auth.getName().equals(orden.getTecnicoAsignadoUsername()))
                .toList();
    }

        @GetMapping("/form-data")
            @PreAuthorize("hasAuthority('orders.read') and hasRole('ADMIN')")
        public ResponseEntity<java.util.Map<String, Object>> formData() {
            return ResponseEntity.ok(service.listarFormData());
        }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('orders.assign_tech','orders.update') and hasRole('ADMIN')")
        public ResponseEntity<?> actualizar(@PathVariable String id, @RequestBody OrdenDeServicioDto dto,
                                            Authentication auth) {
            try {
                boolean isAdmin = isAdmin(auth);
                OrdenDeServicioDto updated = service.actualizarServicio(id, dto, auth.getName(), isAdmin);
                return ResponseEntity.ok(updated);
        } catch (org.springframework.security.access.AccessDeniedException e) {
            throw e;
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Error: " + e.getMessage());
        }
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('orders.pdf','orders.read')")
    public ResponseEntity<?> obtener(@PathVariable String id, Authentication auth) {
        try {
            if (!isAdmin(auth)) {
                service.validarAccesoOrden(id, auth.getName());
            }
            OrdenDeServicioDto dto = service.obtenerServicioPorId(id);
            return ResponseEntity.ok(dto);
        } catch (org.springframework.security.access.AccessDeniedException e) {
            throw e;
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Error: " + e.getMessage());
        }
    }

    @GetMapping("/cliente/{clienteId}")
    @PreAuthorize("hasAuthority('orders.read')")
    public ResponseEntity<?> porCliente(@PathVariable String clienteId, Authentication auth) {
        try {
            List<OrdenDeServicioDto> list = service.obtenerServiciosPorCliente(clienteId);
            return ResponseEntity.ok(ordenesVisiblesPara(list, auth));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Error: " + e.getMessage());
        }
    }

    @GetMapping("/cliente/{clienteId}/{tipoDocumentoId}")
    @PreAuthorize("hasAuthority('orders.read')")
    public ResponseEntity<?> porCliente(@PathVariable String clienteId, @PathVariable String tipoDocumentoId,
                                        Authentication auth) {
        try {
            List<OrdenDeServicioDto> list = service.obtenerServiciosPorCliente(clienteId, tipoDocumentoId);
            return ResponseEntity.ok(ordenesVisiblesPara(list, auth));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Error: " + e.getMessage());
        }
    }

    @GetMapping("/listar")
    @PreAuthorize("hasAuthority('orders.read')")
    public ResponseEntity<?> listar(Authentication auth) {
        try {
            List<OrdenDeServicioDto> list = service.obtenerTodosServicios();
            return ResponseEntity.ok(ordenesVisiblesPara(list, auth));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Error: " + e.getMessage());
        }
    }

    /**
     * Regla 2: devuelve SOLO las órdenes en estado ORDEN_SERVICIO_CREADA (SOC).
     * Usada por la pantalla "Asignar Técnico".
     */
    @GetMapping("/pendientes-asignacion")
    @PreAuthorize("hasAuthority('orders.read') and hasRole('ADMIN')")
    public ResponseEntity<?> pendientesAsignacion() {
        try {
            List<OrdenDeServicioDto> list = service.obtenerOrdenesParaAsignar();
            return ResponseEntity.ok(list);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Error: " + e.getMessage());
        }
    }

    /**
     * Regla 3: asigna un técnico a la orden, cambia estado a SOA y registra auditoría.
     * Body: { "tecnicoUsername": "username_del_tecnico" }
     */
    @PostMapping("/{id}/asignar-tecnico")
    @PreAuthorize("hasAuthority('orders.assign_tech') and hasRole('ADMIN')")
    public ResponseEntity<?> asignarTecnico(@PathVariable String id,
                                             @RequestBody Map<String, String> body,
                                             Authentication auth) {
        try {
            String tecnicoUsername = body.get("tecnicoUsername");
            if (tecnicoUsername == null || tecnicoUsername.isBlank()) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                        .body("El campo 'tecnicoUsername' es obligatorio");
            }
            OrdenDeServicioDto updated = service.asignarTecnico(id, tecnicoUsername.trim(), auth.getName());
            log.info("Técnico {} asignado a orden {} por {}", tecnicoUsername, id, auth.getName());
            return ResponseEntity.ok(updated);
        } catch (Exception e) {
            log.error("Error al asignar técnico a orden {}: {}", id, e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Error: " + e.getMessage());
        }
    }

    /**
     * Regla 4: devuelve SOLO las órdenes asignadas al técnico autenticado.
     * Usada por la pantalla "Responder Orden".
     */
    @GetMapping("/mis-ordenes")
    @PreAuthorize("hasAuthority('orders.read')")
    public ResponseEntity<?> misOrdenes(Authentication auth) {
        try {
            List<OrdenDeServicioDto> list = service.obtenerMisOrdenes(auth.getName());
            return ResponseEntity.ok(list);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Error: " + e.getMessage());
        }
    }

    /**
     * Devuelve órdenes en estado LISTA o REPARADA, listas para entregar.
     */
    @GetMapping("/ordenes-para-entregar")
    @PreAuthorize("hasAuthority('orders.read')")
    public ResponseEntity<?> obtenerOrdenesParaEntregar(Authentication auth) {
        try {
            List<OrdenDeServicioDto> list = service.obtenerOrdenesParaEntregar();
            return ResponseEntity.ok(ordenesVisiblesPara(list, auth));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Error: " + e.getMessage());
        }
    }

    /**
     * Permite a un técnico (o admin) actualizar los campos técnicos de la orden
     * y cambiar su estado (EN_PROCESO, REPARADO, etc.) en una sola llamada.
     * Los técnicos solo pueden actualizar órdenes asignadas a ellos.
     */
    @PutMapping("/{id}/cerrar-tecnico")
    @PreAuthorize("hasAuthority('orders.update')")
    public ResponseEntity<?> cerrarOrdenTecnico(@PathVariable String id,
                                                @RequestBody OrdenDeServicioDto body,
                                                Authentication auth) {
        try {
            String nuevoEstado = body.getEstado();
            if (nuevoEstado == null || nuevoEstado.isBlank()) {
                return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("El campo 'estado' es obligatorio");
            }
            boolean isAdmin = isAdmin(auth);
            if (!isAdmin && "ENTREGADO".equalsIgnoreCase(nuevoEstado.trim())) {
                throw new org.springframework.security.access.AccessDeniedException(
                        "La entrega debe realizarse mediante el flujo de entrega autorizado");
            }
            OrdenDeServicioDto updated = service.cerrarOrdenPorTecnico(id, body, nuevoEstado, auth.getName(), isAdmin);
            log.info("Orden {} actualizada a estado {} por {}", id, nuevoEstado, auth.getName());
            return ResponseEntity.ok(updated);
        } catch (org.springframework.security.access.AccessDeniedException e) {
            throw e;
        } catch (Exception e) {
            log.error("Error al cerrar orden técnica {}: {}", id, e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Error: " + e.getMessage());
        }
    }

    @PostMapping("/{id}/confirmar-pago")
    @PreAuthorize("hasAuthority('orders.update')")
    public ResponseEntity<?> confirmarPago(@PathVariable String id,
                                           @Valid @RequestBody com.inventory.dto.ConfirmarPagoVentaRequest request,
                                           Authentication auth) {
        try {
            return ResponseEntity.ok(service.confirmarPagoOrden(
                    id, request.getFormaPago(), auth.getName(), isAdmin(auth)));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", e.getMessage()));
        }
    }

    /**
     * Marca una orden como ENTREGADA. Accesible para ADMIN y TECNICO.
     */
    @PutMapping("/{id}/entregar")
    @PreAuthorize("hasAuthority('orders.update')")
    public ResponseEntity<?> entregarOrden(@PathVariable String id,
                                       @RequestBody(required = false) Map<String, Boolean> request,
                                       Authentication auth) {
        try {
            OrdenDeServicioDto updated = service.entregarOrden(id, auth.getName(), isAdmin(auth));
            boolean emitFe = request != null && Boolean.TRUE.equals(request.get("emitirFacturaElectronica"));
            cierreFacturacionService.cerrarOrden(id, emitFe);
            updated = service.obtenerServicioPorId(id);
            log.info("Orden {} marcada como ENTREGADA por {}", id, auth.getName());
            return ResponseEntity.ok(updated);
        } catch (org.springframework.security.access.AccessDeniedException e) {
            throw e;
        } catch (Exception e) {
            log.error("Error al entregar orden {}: {}", id, e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Error: " + e.getMessage());
        }
    }

    @PutMapping("/{id}/estado/{estado}")
    @PreAuthorize("hasAuthority('orders.update') and hasRole('ADMIN')")
    public ResponseEntity<?> cambiarEstado(@PathVariable String id, @PathVariable String estado, Authentication auth) {
        try {
            OrdenDeServicioDto updated = service.cambiarEstado(id, estado, auth.getName(), isAdmin(auth));
            return ResponseEntity.ok(updated);
        } catch (org.springframework.security.access.AccessDeniedException e) {
            throw e;
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Error: " + e.getMessage());
        }
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('orders.delete') and hasRole('ADMIN')")
    public ResponseEntity<?> eliminar(@PathVariable String id) {
        try {
            service.eliminarServicio(id);
            return ResponseEntity.ok("Eliminado");
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Error: " + e.getMessage());
        }
    }

    /**
     * Genera el PDF de la orden de servicio y lo devuelve como descarga.
     * El PDF se construye en memoria y no se persiste en disco.
     * ADMIN puede descargar cualquier orden; TECNICO solo las asignadas a él.
     */
    @GetMapping("/{id}/pdf")
    @PreAuthorize("hasAuthority('orders.pdf')")
    public ResponseEntity<byte[]> descargarPdf(@PathVariable String id, Authentication auth) {
        try {
            // El creador necesita imprimir el comprobante antes de que exista una asignación técnica.
            if (!isAdmin(auth)) {
                OrdenDeServicioDto orden = service.obtenerServicioPorId(id);
                boolean esCreador = Objects.equals(auth.getName(), orden.getUsuarioUsername());
                boolean esTecnicoAsignado = Objects.equals(auth.getName(), orden.getTecnicoAsignadoUsername());
                if (!esCreador && !esTecnicoAsignado) {
                    throw new org.springframework.security.access.AccessDeniedException(
                            "Solo el creador o técnico asignado puede imprimir esta orden");
                }
            }

            byte[] pdfBytes = documentoGeneradorService.generarOrdenServicio(id);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_PDF);
            headers.setContentDispositionFormData("attachment", "orden-servicio-" + id + ".pdf");
            headers.setContentLength(pdfBytes.length);

            log.info("PDF generado para orden {} por {}", id, auth.getName());
            return new ResponseEntity<>(pdfBytes, headers, HttpStatus.OK);
        } catch (org.springframework.security.access.AccessDeniedException e) {
            throw e;
        } catch (Exception e) {
            log.error("Error al generar PDF para orden {}", id, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @PostMapping("/{id}/enviar-correo")
    @PreAuthorize("hasAuthority('orders.pdf')")
    public ResponseEntity<?> enviarPdfOrden(@PathVariable String id,
                                             @RequestBody(required = false) Map<String, String> body,
                                             Authentication auth) {
        try {
            OrdenDeServicioDto order = service.obtenerServicioPorId(id);
            if (!isAdmin(auth)
                    && !Objects.equals(auth.getName(), order.getUsuarioUsername())
                    && !Objects.equals(auth.getName(), order.getTecnicoAsignadoUsername())) {
                throw new org.springframework.security.access.AccessDeniedException(
                        "Solo el creador o técnico asignado puede enviar esta orden");
            }
            String destination = body == null || body.get("email") == null || body.get("email").isBlank()
                    ? order.getClienteEmail() : body.get("email");
            byte[] pdf = documentoGeneradorService.generarOrdenServicio(id);
            String sentTo = emailDeliveryService.enviarAdjunto(destination, "Orden de servicio " + id,
                    "Adjuntamos el documento de su orden de servicio " + id + ".", "orden-servicio-" + id + ".pdf", pdf);
            return ResponseEntity.ok(Map.of("message", "Orden enviada a " + sentTo));
        } catch (org.springframework.security.access.AccessDeniedException e) {
            throw e;
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage() == null
                    ? "No se pudo enviar el documento de la orden" : e.getMessage()));
        }
    }

    /** Anula la orden de servicio (activo = false). */
    @PostMapping("/{id}/anular")
    @PreAuthorize("hasAuthority('orders.void') and hasRole('ADMIN')")
    public ResponseEntity<?> anular(@PathVariable String id, Authentication auth) {
        try {
            return ResponseEntity.ok(service.anularOrden(id, auth.getName(), isAdmin(auth)));
        } catch (org.springframework.security.access.AccessDeniedException e) {
            throw e;
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    /** Emite o recupera y devuelve la factura electrónica única de la orden y sus ventas asociadas. */
    @GetMapping("/{id}/pdf-entrega")
    @PreAuthorize("hasAuthority('orders.update')")
    public ResponseEntity<byte[]> descargarPdfEntrega(@PathVariable String id, Authentication auth) {
        try {
            if (!isAdmin(auth)) {
                service.validarAccesoOrden(id, auth.getName());
            }
            byte[] pdfBytes = documentoGeneradorService.generarPdfEntrega(id);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_PDF);
            headers.setContentDispositionFormData("attachment", "documento-interno-" + id + ".pdf");
            headers.setContentLength(pdfBytes.length);
            return new ResponseEntity<>(pdfBytes, headers, HttpStatus.OK);
        } catch (com.inventory.service.FacturacionDeshabilitadaException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        } catch (Exception e) {
            log.error("Error al generar PDF de entrega para orden {}: {}", id, e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @PostMapping("/{id}/pdf-entrega/enviar-correo")
    @PreAuthorize("hasAuthority('orders.update')")
    public ResponseEntity<?> enviarPdfEntrega(@PathVariable String id,
                                               @RequestBody(required = false) Map<String, String> body,
                                               Authentication auth) {
        try {
            OrdenDeServicioDto order = service.obtenerServicioPorId(id);
            if (!isAdmin(auth)) service.validarAccesoOrden(id, auth.getName());
            String destination = body == null || body.get("email") == null || body.get("email").isBlank()
                    ? order.getClienteEmail() : body.get("email");
            byte[] pdf = documentoGeneradorService.generarPdfEntrega(id);
            String sentTo = emailDeliveryService.enviarAdjunto(destination, "Documento de entrega " + id,
                    "Adjuntamos el documento generado para la entrega de su orden " + id + ".",
                    "entrega-" + id + ".pdf", pdf);
            return ResponseEntity.ok(Map.of("message", "Documento de entrega enviado a " + sentTo));
        } catch (org.springframework.security.access.AccessDeniedException e) {
            throw e;
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage() == null
                    ? "No se pudo enviar el documento de entrega" : e.getMessage()));
        }
    }
}
