package com.inventory.service;

import com.inventory.model.Cliente;
import com.inventory.model.EstadoFacturacion;
import com.inventory.model.OrdenDeServicio;
import com.inventory.model.Venta;
import com.inventory.repository.ClienteRepository;
import com.inventory.repository.OrdenDeServicioRepository;
import com.inventory.repository.VentaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class ColaFacturacionService {

    private final VentaRepository ventaRepository;
    private final OrdenDeServicioRepository ordenRepository;
    private final ClienteRepository clienteRepository;
    private final CierreFacturacionService cierreService;

    public ColaFacturacionService(VentaRepository ventaRepository,
                                  OrdenDeServicioRepository ordenRepository,
                                  ClienteRepository clienteRepository,
                                  CierreFacturacionService cierreService) {
        this.ventaRepository = ventaRepository;
        this.ordenRepository = ordenRepository;
        this.clienteRepository = clienteRepository;
        this.cierreService = cierreService;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listarPendientes() {
        List<EstadoFacturacion> estados = List.of(EstadoFacturacion.PENDIENTE_FE, EstadoFacturacion.ERROR_DIAN);
        List<Map<String, Object>> salida = new ArrayList<>();
        for (Venta venta : ventaRepository.findByEstadoFacturacionInAndOrdenDeServicioIdIsNullOrderByFechaDesc(estados)) {
            if (venta.isActivo() && List.of("PAGADA", "FACTURADA").contains(venta.getEstado())) {
                salida.add(item("VENTA", venta.getId(), venta.getFecha(), venta.getEstadoFacturacion(),
                        venta.getMotivoErrorDian(), venta.getCliente(), venta.getTotalVenta()));
            }
        }
        for (OrdenDeServicio orden : ordenRepository.findByEstadoFacturacionInAndEntregadoTrueOrderByFechaEntregaDesc(estados)) {
            salida.add(item("ORDEN_SERVICIO", orden.getId(), orden.getFechaEntrega(), orden.getEstadoFacturacion(),
                    orden.getMotivoErrorDian(), orden.getCliente(), orden.getTotalCosto()));
        }
        return salida;
    }

    public CierreFacturacionService.Resultado reintentarVenta(String id, Map<String, String> datosCliente) {
        Venta venta = ventaRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("Venta no encontrada."));
        actualizarCliente(venta.getCliente(), datosCliente);
        return cierreService.cerrarVenta(id, true);
    }

    public CierreFacturacionService.Resultado reintentarOrden(String id, Map<String, String> datosCliente) {
        OrdenDeServicio orden = ordenRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("Orden no encontrada."));
        actualizarCliente(orden.getCliente(), datosCliente);
        return cierreService.cerrarOrden(id, true);
    }

    private void actualizarCliente(Cliente cliente, Map<String, String> datos) {
        if (cliente == null || datos == null) return;
        if (valor(datos, "nit") != null) cliente.setNit(valor(datos, "nit"));
        if (valor(datos, "nombre") != null) cliente.setNombre(valor(datos, "nombre"));
        if (valor(datos, "apellido") != null) cliente.setApellido(valor(datos, "apellido"));
        if (valor(datos, "telefono") != null) cliente.setTelefono(valor(datos, "telefono"));
        if (valor(datos, "email") != null) cliente.setEmail(valor(datos, "email"));
        if (valor(datos, "direccion") != null) cliente.setDireccion(valor(datos, "direccion"));
        clienteRepository.save(cliente);
    }

    private String valor(Map<String, String> datos, String key) {
        String value = datos.get(key);
        return value == null || value.isBlank() ? null : value.trim();
    }

    private Map<String, Object> item(String tipo, String id, java.time.LocalDateTime fecha,
                                     EstadoFacturacion estado, String mensaje, Cliente cliente,
                                     java.math.BigDecimal total) {
        Map<String, Object> value = new LinkedHashMap<>();
        value.put("tipoOrigen", tipo);
        value.put("origenId", id);
        value.put("fecha", fecha);
        value.put("estado", estado.name());
        value.put("mensaje", mensaje);
        value.put("clienteId", cliente == null ? null : cliente.getId());
        value.put("cliente", cliente == null ? "Consumidor final" : (cliente.getNombre() + " " + cliente.getApellido()).trim());
        value.put("documento", cliente == null ? "" : cliente.getNit());
        value.put("email", cliente == null ? "" : cliente.getEmail());
        value.put("telefono", cliente == null ? "" : cliente.getTelefono());
        value.put("direccion", cliente == null ? "" : cliente.getDireccion());
        value.put("total", total);
        return value;
    }
}
