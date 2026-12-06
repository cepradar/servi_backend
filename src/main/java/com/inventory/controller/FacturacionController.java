package com.inventory.controller;

import com.inventory.model.Cliente;
import com.inventory.model.Factura;
import com.inventory.repository.ClienteRepository;
import com.inventory.repository.FacturaRepository;
import com.inventory.service.ColaFacturacionService;
import com.inventory.service.CierreFacturacionService;
import com.inventory.service.DianTransmisionService;
import com.inventory.service.DocumentoGeneradorService;
import com.inventory.service.FacturaEmailService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/** Módulo de gestión de facturas electrónicas. */
@RestController
@RequestMapping("/api/facturacion")
public class FacturacionController {

    private final FacturaRepository facturaRepository;
    private final ClienteRepository clienteRepository;
    private final DocumentoGeneradorService documentos;
    private final DianTransmisionService transmision;
    private final FacturaEmailService emailService;
    private final ColaFacturacionService colaFacturacion;
    private final CierreFacturacionService cierreFacturacion;

    public FacturacionController(FacturaRepository facturaRepository, ClienteRepository clienteRepository,
                                 DocumentoGeneradorService documentos, DianTransmisionService transmision,
                                 FacturaEmailService emailService, ColaFacturacionService colaFacturacion,
                                 CierreFacturacionService cierreFacturacion) {
        this.facturaRepository = facturaRepository;
        this.clienteRepository = clienteRepository;
        this.documentos = documentos;
        this.transmision = transmision;
        this.emailService = emailService;
        this.colaFacturacion = colaFacturacion;
        this.cierreFacturacion = cierreFacturacion;
    }

    @GetMapping("/pendientes")
    @PreAuthorize("hasAuthority('invoices.read') and hasAnyRole('ADMIN','TECNICO')")
    public List<Map<String, Object>> pendientes() {
        return colaFacturacion.listarPendientes();
    }

    @PostMapping("/pendientes/venta/{id}/reintentar")
    @PreAuthorize("hasAnyAuthority('invoices.resend','invoices.update')")
    public ResponseEntity<?> reintentarVenta(@PathVariable String id,
                                             @RequestBody(required = false) Map<String, String> datosCliente) {
        return ResponseEntity.ok(colaFacturacion.reintentarVenta(id, datosCliente));
    }

    @PostMapping("/pendientes/orden/{id}/reintentar")
    @PreAuthorize("hasAnyAuthority('invoices.resend','invoices.update')")
    public ResponseEntity<?> reintentarOrden(@PathVariable String id,
                                             @RequestBody(required = false) Map<String, String> datosCliente) {
        return ResponseEntity.ok(colaFacturacion.reintentarOrden(id, datosCliente));
    }

    @GetMapping
    @PreAuthorize("hasAuthority('invoices.read') and hasAnyRole('ADMIN','TECNICO')")
    public List<Map<String, Object>> listar(
            @RequestParam(defaultValue = "") String estado,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
            @RequestParam(defaultValue = "") String cliente, Authentication authentication) {
        LocalDate d = desde != null ? desde : LocalDate.of(2000, 1, 1);
        LocalDate h = hasta != null ? hasta : LocalDate.now().plusYears(1);
        boolean admin = authentication.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        List<Factura> facturas = admin
            ? facturaRepository.buscar(estado.trim().toUpperCase(), d.atStartOfDay(), h.plusDays(1).atStartOfDay())
            : facturaRepository.buscarParaTecnico(estado.trim().toUpperCase(), d.atStartOfDay(),
                h.plusDays(1).atStartOfDay(), authentication.getName());

        Set<Long> ids = facturas.stream().map(Factura::getClienteId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, Cliente> clientes = clienteRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Cliente::getId, c -> c));
        String filtro = cliente.trim().toLowerCase();

        List<Map<String, Object>> out = new ArrayList<>();
        for (Factura f : facturas) {
            Cliente c = clientes.get(f.getClienteId());
            String nombre = c == null ? "Consumidor final" : ((c.getNombre() == null ? "" : c.getNombre()) + " "
                    + (c.getApellido() == null ? "" : c.getApellido())).trim();
            String doc = c == null || c.getNit() == null ? "" : c.getNit();
            if (!filtro.isEmpty() && !nombre.toLowerCase().contains(filtro) && !doc.toLowerCase().contains(filtro)) continue;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", f.getId());
            m.put("consecutivo", f.getConsecutivoDian());
            m.put("fechaExpedicion", f.getFechaExpedicion());
            m.put("cliente", nombre);
            m.put("documento", doc);
            m.put("email", c == null ? null : c.getEmail());
            m.put("tipoOrigen", f.getTipoOrigen());
            m.put("origenId", f.getOrigenId());
            m.put("total", f.getTotal());
            m.put("estado", f.getEstadoDian());
            m.put("cufe", f.getCufe());
            m.put("firmado", f.isXmlFirmadoOk());
            m.put("mensaje", f.getMensajeDian());
            out.add(m);
        }
        return out;
    }

    @GetMapping("/{id}/pdf")
    @PreAuthorize("hasAnyAuthority('invoices.pdf','invoices.read') and @facturaAccesoService.puedeAcceder(authentication, #id)")
    public ResponseEntity<byte[]> pdf(@PathVariable Long id) throws Exception {
        Factura f = buscar(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + f.getConsecutivoDian() + ".pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(documentos.generarFacturaElectronica(f));
    }

    @GetMapping("/{id}/xml")
    @PreAuthorize("hasAuthority('invoices.xml') and @facturaAccesoService.puedeAcceder(authentication, #id)")
    public ResponseEntity<byte[]> xml(@PathVariable Long id) throws Exception {
        Factura f = buscar(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + f.getConsecutivoDian() + ".xml\"")
                .contentType(MediaType.APPLICATION_XML)
                .body(transmision.obtenerXml(id).getBytes(StandardCharsets.UTF_8));
    }

    @PostMapping("/{id}/reenviar")
    @PreAuthorize("hasAnyAuthority('invoices.resend','invoices.update') and @facturaAccesoService.puedeAcceder(authentication, #id)")
    public ResponseEntity<?> reenviar(@PathVariable Long id) {
        try {
            Factura f = transmision.transmitir(id);
            cierreFacturacion.sincronizarOrigen(f);
            return ResponseEntity.ok(Map.of("estado", f.getEstadoDian(),
                    "mensaje", f.getMensajeDian() == null ? "" : f.getMensajeDian()));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }

    @PostMapping("/{id}/enviar-correo")
    @PreAuthorize("hasAuthority('invoices.email') and @facturaAccesoService.puedeAcceder(authentication, #id)")
    public ResponseEntity<?> enviarCorreo(@PathVariable Long id, @RequestBody(required = false) Map<String, String> body) {
        try {
            String destino = emailService.enviar(buscar(id), body == null ? null : body.get("email"));
            return ResponseEntity.ok(Map.of("message", "Documento interno enviado a " + destino));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("message", String.valueOf(e.getMessage())));
        }
    }

    @GetMapping("/{id}/logs")
    @PreAuthorize("hasAuthority('invoices.read') and @facturaAccesoService.puedeAcceder(authentication, #id)")
    public List<Map<String, Object>> logs(@PathVariable Long id) {
        return transmision.logs(id).stream().map(l -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", l.getId());
            m.put("intento", l.getIntentos());
            m.put("fecha", l.getFechaIntento());
            m.put("resultado", l.getResultado());
            m.put("respuesta", l.getRespuestaRecibida());
            return m;
        }).collect(Collectors.toList());
    }

    private Factura buscar(Long id) {
        return facturaRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Factura no encontrada: " + id));
    }
}
