package com.inventory.service;

import com.inventory.model.EstadoFacturacion;
import com.inventory.model.Factura;
import com.inventory.model.OrdenDeServicio;
import com.inventory.model.Venta;
import com.inventory.repository.OrdenDeServicioRepository;
import com.inventory.repository.VentaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Optional;

@Service
public class CierreFacturacionService {

    private static final Logger log = LoggerFactory.getLogger(CierreFacturacionService.class);

    private final EnvaseFacturacionService envaseService;
    private final FacturacionElectronicaService facturacionService;
    private final DianTransmisionService transmisionService;
    private final VentaRepository ventaRepository;
    private final OrdenDeServicioRepository ordenRepository;
    private final TransactionTemplate transactionTemplate;

    public CierreFacturacionService(EnvaseFacturacionService envaseService,
                                    FacturacionElectronicaService facturacionService,
                                    DianTransmisionService transmisionService,
                                    VentaRepository ventaRepository,
                                    OrdenDeServicioRepository ordenRepository,
                                    TransactionTemplate transactionTemplate) {
        this.envaseService = envaseService;
        this.facturacionService = facturacionService;
        this.transmisionService = transmisionService;
        this.ventaRepository = ventaRepository;
        this.ordenRepository = ordenRepository;
        this.transactionTemplate = transactionTemplate;
    }

    public Resultado cerrarVenta(String ventaId, boolean solicitada) {
        Venta venta = ventaRepository.findById(ventaId)
                .orElseThrow(() -> new IllegalArgumentException("Venta no encontrada: " + ventaId));
        boolean obligatoria = venta.getSede() != null && politicaObligatoria(venta.getSede().getCodigoSede());
        if (!obligatoria && !solicitada) return resultadoPendiente(null);
        try {
            Optional<Factura> factura = facturacionService.emitirParaVentaDirecta(ventaId);
            if (factura.isEmpty()) return resultadoPendiente(null);
            Factura transmitida = transmisionService.transmitir(factura.get().getId());
            actualizarOrigenVenta(ventaId, estadoDesdeFactura(transmitida), transmitida.getMensajeDian());
            return new Resultado(transmitida.getEstadoDian().equals("APROBADA"), transmitida.getId(),
                    transmitida.getEstadoDian(), transmitida.getMensajeDian());
        } catch (Exception ex) {
            marcarErrorVenta(ventaId, ex);
            return new Resultado(false, null, "ERROR_DIAN", mensaje(ex));
        }
    }

    public Resultado cerrarOrden(String ordenId, boolean solicitada) {
        OrdenDeServicio orden = ordenRepository.findById(ordenId)
                .orElseThrow(() -> new IllegalArgumentException("Orden no encontrada: " + ordenId));
        boolean obligatoria = orden.getSede() != null && politicaObligatoria(orden.getSede().getCodigoSede());
        if (!obligatoria && !solicitada) return resultadoPendiente(null);
        try {
            Factura factura = facturacionService.emitirParaOrden(ordenId);
            Factura transmitida = transmisionService.transmitir(factura.getId());
            actualizarOrigenOrden(ordenId, estadoDesdeFactura(transmitida), transmitida.getMensajeDian());
            return new Resultado(transmitida.getEstadoDian().equals("APROBADA"), transmitida.getId(),
                    transmitida.getEstadoDian(), transmitida.getMensajeDian());
        } catch (Exception ex) {
            marcarErrorOrden(ordenId, ex);
            return new Resultado(false, null, "ERROR_DIAN", mensaje(ex));
        }
    }

    private boolean politicaObligatoria(String codigoSede) {
        try {
            return envaseService.politicaParaSede(codigoSede).facturacionElectronicaObligatoria();
        } catch (FacturacionDeshabilitadaException ex) {
            return false;
        }
    }

    public void sincronizarOrigen(Factura factura) {
        EstadoFacturacion estado = estadoDesdeFactura(factura);
        if (Factura.ORIGEN_VENTA_DIRECTA.equals(factura.getTipoOrigen())) {
            actualizarOrigenVenta(factura.getOrigenId(), estado, factura.getMensajeDian());
        } else {
            actualizarOrigenOrden(factura.getOrigenId(), estado, factura.getMensajeDian());
        }
    }

    private EstadoFacturacion estadoDesdeFactura(Factura factura) {
        return "ERROR_DIAN".equals(factura.getEstadoDian())
                ? EstadoFacturacion.ERROR_DIAN
                : ("APROBADA".equals(factura.getEstadoDian())
                    ? EstadoFacturacion.FACTURADA_FE : EstadoFacturacion.PENDIENTE_FE);
    }

    private void actualizarOrigenVenta(String id, EstadoFacturacion estado, String motivo) {
        transactionTemplate.executeWithoutResult(status -> ventaRepository.findById(id).ifPresent(v -> {
            v.setEstadoFacturacion(estado);
            v.setMotivoErrorDian(estado == EstadoFacturacion.ERROR_DIAN ? motivo : null);
            ventaRepository.save(v);
        }));
    }

    private void actualizarOrigenOrden(String id, EstadoFacturacion estado, String motivo) {
        transactionTemplate.executeWithoutResult(status -> {
            ordenRepository.findById(id).ifPresent(o -> {
                o.setEstadoFacturacion(estado);
                o.setMotivoErrorDian(estado == EstadoFacturacion.ERROR_DIAN ? motivo : null);
                ordenRepository.save(o);
            });
            for (Venta venta : ventaRepository.findByOrdenDeServicioId(id)) {
                venta.setEstadoFacturacion(estado);
                venta.setMotivoErrorDian(estado == EstadoFacturacion.ERROR_DIAN ? motivo : null);
                ventaRepository.save(venta);
            }
        });
    }

    private void marcarErrorVenta(String id, Exception ex) {
        log.warn("La venta {} se cerró, pero falló la facturación DIAN: {}", id, ex.getMessage());
        actualizarOrigenVenta(id, EstadoFacturacion.ERROR_DIAN, mensaje(ex));
    }

    private void marcarErrorOrden(String id, Exception ex) {
        log.warn("La orden {} se cerró, pero falló la facturación DIAN: {}", id, ex.getMessage());
        actualizarOrigenOrden(id, EstadoFacturacion.ERROR_DIAN, mensaje(ex));
    }

    private Resultado resultadoPendiente(Long id) {
        return new Resultado(false, id, "PENDIENTE_FE", "Factura electrónica no solicitada.");
    }

    private String mensaje(Exception ex) {
        String value = ex.getMessage();
        return value == null || value.isBlank() ? ex.getClass().getSimpleName() : value;
    }

    public record Resultado(boolean emitida, Long facturaId, String estado, String mensaje) {}
}
