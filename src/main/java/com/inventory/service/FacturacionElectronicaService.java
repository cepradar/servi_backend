package com.inventory.service;

import com.inventory.config.DianProperties;
import com.inventory.model.*;
import com.inventory.repository.FacturaDetalleOrigenRepository;
import com.inventory.repository.FacturaLineaRepository;
import com.inventory.repository.FacturaRepository;
import com.inventory.repository.OrdenDeServicioRepository;
import com.inventory.repository.VentaRepository;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Emite el documento fiscal único (FE-XXXXXX) de una Orden de Servicio (con o sin ventas asociadas)
 * o de una Venta Directa, y lo persiste en facturas / factura_detalles_origen.
 * No modifica los módulos operativos salvo marcar la venta directa como FACTURADA.
 */
@Service
public class FacturacionElectronicaService {

    private static final Logger log = LoggerFactory.getLogger(FacturacionElectronicaService.class);
    private static final BigDecimal CIEN = new BigDecimal("100");

    private final FacturaRepository facturaRepository;
    private final FacturaLineaRepository lineaRepository;
    private final FacturaDetalleOrigenRepository origenRepository;
    private final OrdenDeServicioRepository ordenRepository;
    private final VentaRepository ventaRepository;
    private final DianProperties dian;
    private final FacturacionConfigService configService;

    FacturacionElectronicaService(FacturaRepository facturaRepository,
                                  FacturaDetalleOrigenRepository origenRepository,
                                  OrdenDeServicioRepository ordenRepository,
                                  VentaRepository ventaRepository,
                                  DianProperties dian,
                                  FacturacionConfigService configService) {
        this(facturaRepository, null, origenRepository, ordenRepository,
                ventaRepository, dian, configService);
    }

    @Autowired
    public FacturacionElectronicaService(FacturaRepository facturaRepository,
                                         FacturaLineaRepository lineaRepository,
                                         FacturaDetalleOrigenRepository origenRepository,
                                         OrdenDeServicioRepository ordenRepository,
                                         VentaRepository ventaRepository,
                                         DianProperties dian,
                                         FacturacionConfigService configService) {
        this.configService = configService;
        this.facturaRepository = facturaRepository;
        this.lineaRepository = lineaRepository;
        this.origenRepository = origenRepository;
        this.ordenRepository = ordenRepository;
        this.ventaRepository = ventaRepository;
        this.dian = dian;
    }

    /** Línea unificada del detalle de la factura (mano de obra o repuesto/producto). */
    @Getter
    @AllArgsConstructor
    public static class FacturaItem {
        private final BigDecimal cantidad;
        private final String codigo;
        private final String descripcion;
        private final String tipo;
        private final BigDecimal valorUnitario;
        private final BigDecimal ivaPorcentaje;
        private final BigDecimal total;
    }

    /** Orígenes e ítems de una factura ya emitida, listos para alimentar el reporte. */
    @Getter
    @AllArgsConstructor
    public static class FacturaContexto {
        private final Factura factura;
        private final OrdenDeServicio orden;
        private final List<Venta> ventas;
        private final Cliente cliente;
        private final List<FacturaItem> items;
    }

    // ── Consultas ────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public Optional<Factura> buscarPorOrden(String ordenId) {
        return origenRepository.findFirstByOrdenDeServicioId(ordenId).map(FacturaDetalleOrigen::getFactura);
    }

    @Transactional(readOnly = true)
    public Optional<Factura> buscarPorVenta(String ventaId) {
        return origenRepository.findFirstByVentaId(ventaId).map(FacturaDetalleOrigen::getFactura);
    }

    /** Reconstruye orígenes e ítems a partir de los vínculos persistidos. */
    @Transactional(readOnly = true)
    public FacturaContexto cargarContexto(Factura factura) {
        OrdenDeServicio orden = null;
        List<Venta> ventas = new ArrayList<>();
        for (FacturaDetalleOrigen o : origenRepository.findByFacturaId(factura.getId())) {
            if (o.getOrdenDeServicioId() != null) {
                orden = ordenRepository.findById(o.getOrdenDeServicioId()).orElse(null);
            }
            if (o.getVentaId() != null) {
                ventaRepository.findById(o.getVentaId()).ifPresent(ventas::add);
            }
        }
        Cliente cliente = orden != null ? orden.getCliente()
                : (!ventas.isEmpty() ? ventas.get(0).getCliente() : null);
        List<FacturaItem> items = lineaRepository == null ? List.of()
                : lineaRepository.findByFacturaIdOrderByIdAsc(factura.getId()).stream()
                .map(l -> new FacturaItem(l.getCantidad(), l.getCodigo(), l.getDescripcion(),
                        l.getTipoItem(), l.getPrecioUnitario(), l.getPorcentajeIva(), l.getTotal()))
                .toList();
        if (items.isEmpty()) items = construirItems(orden, ventas);
        return new FacturaContexto(factura, orden, ventas, cliente, items);
    }

    // ── Emisión ──────────────────────────────────────────────────────────────

    /** Emite (o devuelve la ya emitida) la factura única de una orden y sus ventas pagadas/facturadas. */
    @Transactional
    public Factura emitirParaOrden(String ordenId) {
        OrdenDeServicio orden = ordenRepository.findByIdParaActualizacion(ordenId)
                .orElseThrow(() -> new RuntimeException("Orden no encontrada: " + ordenId));
        Optional<Factura> existente = buscarPorOrden(ordenId);
        if (existente.isPresent()) return existente.get();
        if (!orden.isPagoConfirmado()) {
            throw new IllegalStateException("Debe confirmarse el pago de la orden antes de emitir el documento.");
        }

        List<Venta> ventas = new ArrayList<>();
        for (Venta v : ventaRepository.findByOrdenDeServicioId(ordenId)) {
            if (!v.isActivo()) continue;
            if (!"PAGADA".equals(v.getEstado()) && !"FACTURADA".equals(v.getEstado())) {
                throw new IllegalStateException("La venta " + v.getId() + " debe pagarse antes de facturar la orden.");
            }
            if (orden.getCliente() == null || v.getCliente() == null || orden.getCliente().getId() == null
                    || !Objects.equals(orden.getCliente().getId(), v.getCliente().getId())) {
                throw new IllegalStateException("La venta " + v.getId() + " no pertenece al cliente de la orden.");
            }
            if (origenRepository.existsByVentaId(v.getId())) {
                throw new IllegalStateException("La venta " + v.getId() + " ya está asociada a otra factura.");
            }
            ventas.add(v);
        }
        String tipo = ventas.isEmpty() ? Factura.ORIGEN_OS_PURO : Factura.ORIGEN_OS_CON_VENTA;
        String medioPago = nvl(orden.getFormaPago(),
                ventas.isEmpty() ? "EFECTIVO" : nvl(ventas.get(0).getFormaPago(), "EFECTIVO"));

        Factura f = persistir(tipo, orden.getId(), orden.getCliente(),
                orden.getSede() != null ? orden.getSede().getCodigoSede() : null,
                medioPago, construirItems(orden, ventas));
        vincular(f, orden.getId(), null);
        for (Venta v : ventas) vincular(f, null, v.getId());
        log.info("Factura {} emitida para orden {} ({} venta(s) asociada(s))", f.getConsecutivoDian(), ordenId, ventas.size());
        return f;
    }

    /**
     * Emite la factura de una venta de mostrador. Devuelve vacío si la venta pertenece a una orden
     * (se factura con la orden) o aún no está pagada.
     */
    @Transactional
    public Optional<Factura> emitirParaVentaDirecta(String ventaId) {
        Venta venta = ventaRepository.findByIdForUpdate(ventaId)
            .orElseThrow(() -> new RuntimeException("Venta no encontrada: " + ventaId));
        Optional<Factura> existente = buscarPorVenta(ventaId);
        if (existente.isPresent()) return existente;

        boolean facturable = venta.isActivo()
                && ("PAGADA".equals(venta.getEstado()) || "FACTURADA".equals(venta.getEstado()));
        if (venta.getOrdenDeServicioId() != null || !facturable) return Optional.empty();

        Factura f = persistir(Factura.ORIGEN_VENTA_DIRECTA, venta.getId(), venta.getCliente(),
                venta.getSede() != null ? venta.getSede().getCodigoSede() : null,
                nvl(venta.getFormaPago(), "EFECTIVO"), construirItems(null, List.of(venta)));
        vincular(f, null, venta.getId());
        venta.setEstado("FACTURADA");
        ventaRepository.save(venta);
        log.info("Factura {} emitida para venta directa {}", f.getConsecutivoDian(), ventaId);
        return Optional.of(f);
    }

    // ── Internos ─────────────────────────────────────────────────────────────

    private Factura persistir(String tipoOrigen, String origenId, Cliente cliente, String codigoSede,
                              String medioPago, List<FacturaItem> items) {
        BigDecimal total = BigDecimal.ZERO;
        BigDecimal iva = BigDecimal.ZERO;
        for (FacturaItem it : items) {
            total = total.add(it.getTotal());
            iva = iva.add(ivaIncluido(it));
        }
        total = total.setScale(2, RoundingMode.HALF_UP);
        iva = iva.setScale(2, RoundingMode.HALF_UP);

        FacturacionConfigService.ReservaFactura reserva = configService.reservarSiguienteDian(codigoSede);
        FacturacionConfigService.NumeroFactura numeroFactura = reserva.numero();
        EnvaseFacturacion envase = reserva.envase();
        LocalDateTime ahora = LocalDateTime.now();

        Factura f = new Factura();
        f.setEnvaseFacturacion(envase);
        f.setEmisorRazonSocial(envase.getRazonSocial());
        f.setEmisorNit(envase.getNit());
        f.setEmisorDireccion(envase.getDireccion());
        f.setEmisorCiudad(envase.getCiudad());
        f.setEmisorTelefono(envase.getTelefono());
        f.setEmisorCorreo(envase.getCorreo());
        f.setEmisorResponsabilidadFiscal(envase.getResponsabilidadFiscal());
        f.setPrefijo(numeroFactura.prefijo());
        f.setNumero(numeroFactura.numero());
        f.setConsecutivoDian(numeroFactura.formato());
        f.setResolucionNumero(envase.getResolucionNumero() == null ? "" : envase.getResolucionNumero());
        f.setResolucionFecha(envase.getResolucionFecha());
        f.setRangoDesde(envase.getRangoDesde());
        f.setRangoHasta(envase.getRangoHasta());
        f.setVigenciaMeses(envase.getVigenciaMeses());
        f.setTipoOrigen(tipoOrigen);
        f.setOrigenId(origenId);
        f.setClienteId(cliente != null ? cliente.getId() : null);
        f.setCodigoSede(codigoSede);
        f.setFechaExpedicion(ahora);
        f.setFechaVencimiento(ahora.toLocalDate());
        f.setFormaPago("CONTADO");
        f.setMedioPago(medioPago);
        f.setSubtotal(total.subtract(iva));
        f.setDescuentos(BigDecimal.ZERO);
        f.setIva(iva);
        f.setTotal(total);
        f.setEstadoDian("PENDIENTE");
        Factura guardada = facturaRepository.save(f);
        for (FacturaItem item : items) {
            BigDecimal valorIva = ivaIncluido(item).setScale(2, RoundingMode.HALF_UP);
            FacturaLinea linea = new FacturaLinea();
            linea.setFactura(guardada);
            linea.setTipoItem(item.getTipo());
            linea.setCodigo(item.getCodigo());
            linea.setDescripcion(item.getDescripcion());
            linea.setCantidad(item.getCantidad());
            linea.setPrecioUnitario(item.getValorUnitario());
            linea.setPorcentajeIva(item.getIvaPorcentaje());
            linea.setSubtotal(item.getTotal().subtract(valorIva));
            linea.setValorIva(valorIva);
            linea.setTotal(item.getTotal());
            if (lineaRepository != null) lineaRepository.save(linea);
        }
        return guardada;
    }

    private void vincular(Factura factura, String ordenId, String ventaId) {
        FacturaDetalleOrigen o = new FacturaDetalleOrigen();
        o.setFactura(factura);
        o.setOrdenDeServicioId(ordenId);
        o.setVentaId(ventaId);
        origenRepository.save(o);
    }

    private List<FacturaItem> construirItems(OrdenDeServicio orden, List<Venta> ventas) {
        List<FacturaItem> items = new ArrayList<>();
        if (orden != null && orden.getDetalle() != null) {
            for (OrdenDeServicioDetalle d : orden.getDetalle()) {
                if (!d.isActivo()) continue;
                BigDecimal cant = BigDecimal.valueOf(d.getCantidad() != null ? d.getCantidad() : 1);
                BigDecimal precio = d.getPrecioUnitario() != null ? d.getPrecioUnitario() : BigDecimal.ZERO;
                Servicio s = d.getServicio();
                items.add(new FacturaItem(cant, s != null ? nvl(s.getCodigo(), "") : "",
                        s != null ? nvl(s.getNombre(), "Servicio técnico") : "Servicio técnico",
                        "Servicio", precio,
                        s != null && s.getImpuesto() != null ? s.getImpuesto() : BigDecimal.ZERO,
                        precio.multiply(cant)));
            }
        }
        for (Venta v : ventas) {
            if (v.getDescuento().signum() != 0) {
                throw new IllegalStateException("No se puede generar el documento: la venta tiene un descuento global que requiere revisión.");
            }
            if (v.getDetalles() == null) continue;
            for (VentaDetalle vd : v.getDetalles()) {
                if (vd.getDescuento().signum() != 0) {
                    throw new IllegalStateException("No se puede generar el documento: una línea tiene un descuento que requiere revisión.");
                }
                Product p = vd.getProduct();
                BigDecimal cant = BigDecimal.valueOf(vd.getCantidad() != null ? vd.getCantidad() : 1);
                BigDecimal precio = vd.getPrecioUnitario() != null ? vd.getPrecioUnitario() : BigDecimal.ZERO;
                BigDecimal total = vd.getSubtotal() != null ? vd.getSubtotal() : precio.multiply(cant);
                boolean servicio = "SERVICIO".equalsIgnoreCase(vd.getTipoItem());
                items.add(new FacturaItem(cant, p != null ? nvl(p.getId(), "") : "",
                        p != null ? nvl(p.getName(), "Producto") : "Producto",
                        servicio ? "Servicio" : "Bien", precio,
                        p != null && p.getImpuesto() != null ? p.getImpuesto() : BigDecimal.ZERO, total));
            }
        }
        return items;
    }

    /** Los precios del sistema se manejan con IVA incluido: el total cobrado no cambia al facturar. */
    public static BigDecimal ivaIncluido(FacturaItem it) {
        BigDecimal tasa = it.getIvaPorcentaje() != null ? it.getIvaPorcentaje() : BigDecimal.ZERO;
        if (tasa.signum() == 0) return BigDecimal.ZERO;
        BigDecimal base = it.getTotal().divide(BigDecimal.ONE.add(tasa.divide(CIEN, 6, RoundingMode.HALF_UP)),
                6, RoundingMode.HALF_UP);
        return it.getTotal().subtract(base);
    }

    private static String nvl(String s, String def) {
        return s != null && !s.isBlank() ? s : def;
    }
}
