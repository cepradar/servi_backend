package com.inventory.service;

import com.inventory.config.DianProperties;
import com.inventory.model.Cliente;
import com.inventory.model.EnvaseFacturacion;
import com.inventory.model.Factura;
import com.inventory.model.FacturaDetalleOrigen;
import com.inventory.model.OrdenDeServicio;
import com.inventory.model.OrdenDeServicioDetalle;
import com.inventory.model.Product;
import com.inventory.model.Servicio;
import com.inventory.model.Venta;
import com.inventory.model.VentaDetalle;
import com.inventory.repository.FacturaDetalleOrigenRepository;
import com.inventory.repository.FacturaRepository;
import com.inventory.repository.OrdenDeServicioRepository;
import com.inventory.repository.VentaRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FacturacionElectronicaServiceTest {

    @Test
    void noFacturaParcialmenteUnaOrdenConVentaAbierta() {
        FacturaRepository facturas = mock(FacturaRepository.class);
        FacturaDetalleOrigenRepository origenes = mock(FacturaDetalleOrigenRepository.class);
        OrdenDeServicioRepository ordenes = mock(OrdenDeServicioRepository.class);
        VentaRepository ventas = mock(VentaRepository.class);
        FacturacionConfigService configuracion = mock(FacturacionConfigService.class);
        FacturacionElectronicaService service = new FacturacionElectronicaService(
                facturas, origenes, ordenes, ventas, mock(DianProperties.class), configuracion);
        Venta venta = new Venta();
        venta.setId("V-1");
        venta.setEstado("ABIERTA");
        when(ordenes.findByIdParaActualizacion("OS-1")).thenReturn(Optional.of(new OrdenDeServicio()));
        when(ventas.findByOrdenDeServicioId("OS-1")).thenReturn(List.of(venta));

        assertThrows(IllegalStateException.class, () -> service.emitirParaOrden("OS-1"));
        verify(configuracion, never()).reservarSiguienteDian(any());
        verify(facturas, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void consolidaServiciosYProductosYReutilizaLaFacturaExistente() {
        FacturaRepository facturas = mock(FacturaRepository.class);
        FacturaDetalleOrigenRepository origenes = mock(FacturaDetalleOrigenRepository.class);
        OrdenDeServicioRepository ordenes = mock(OrdenDeServicioRepository.class);
        VentaRepository ventas = mock(VentaRepository.class);
        FacturacionConfigService configuracion = mock(FacturacionConfigService.class);
        DianProperties dian = mock(DianProperties.class);
        when(dian.getIvaServicio()).thenReturn(BigDecimal.ZERO);
        FacturacionElectronicaService service = new FacturacionElectronicaService(
                facturas, origenes, ordenes, ventas, dian, configuracion);
        Cliente cliente = new Cliente();
        cliente.setId(1L);
        OrdenDeServicio orden = new OrdenDeServicio();
        orden.setId("OS-1");
        orden.setCliente(cliente);
        orden.setPagoConfirmado(true);
        orden.setFormaPago("TRANSFERENCIA");
        Servicio diagnostico = new Servicio("S1", "Diagnóstico", BigDecimal.ZERO, "DIAGNOSTICO");
        Servicio reparacion = new Servicio("S2", "Reparación", BigDecimal.ZERO, "REPARACION");
        orden.setDetalle(List.of(
                new OrdenDeServicioDetalle(orden, diagnostico, 1, 1, new BigDecimal("40.00"), "test"),
                new OrdenDeServicioDetalle(orden, reparacion, 2, 1, new BigDecimal("100.00"), "test")));
        Product producto = new Product();
        producto.setId("P1");
        producto.setName("Repuesto");
        Product segundoProducto = new Product();
        segundoProducto.setId("P2");
        segundoProducto.setName("Repuesto adicional");
        Venta venta = new Venta();
        venta.setId("V-1");
        venta.setCliente(cliente);
        venta.setEstado("PAGADA");
        venta.setDetalles(List.of(new VentaDetalle(venta, producto, 2, new BigDecimal("80.00")),
            new VentaDetalle(venta, segundoProducto, 1, new BigDecimal("45.00"))));
        when(ordenes.findByIdParaActualizacion("OS-1")).thenReturn(Optional.of(orden));
        when(ventas.findByOrdenDeServicioId("OS-1")).thenReturn(List.of(venta));
        EnvaseFacturacion envase = new EnvaseFacturacion();
        envase.setCodigo("TEST");
        envase.setPrefijo("FE");
        when(configuracion.reservarSiguienteDian(any())).thenReturn(
                new FacturacionConfigService.ReservaFactura(
                        new FacturacionConfigService.NumeroFactura("FE", 1), envase));
        when(facturas.save(any(Factura.class))).thenAnswer(invocation -> {
            Factura factura = invocation.getArgument(0);
            factura.setId(10L);
            return factura;
        });

        Factura factura = service.emitirParaOrden("OS-1");

        assertEquals(new BigDecimal("345.00"), factura.getTotal());
        assertEquals(Factura.ORIGEN_OS_CON_VENTA, factura.getTipoOrigen());
        assertNull(factura.getCufe());
        assertNull(factura.getQrCode());
        ArgumentCaptor<FacturaDetalleOrigen> origenCaptor = ArgumentCaptor.forClass(FacturaDetalleOrigen.class);
        verify(origenes, times(2)).save(origenCaptor.capture());
        when(origenes.findByFacturaId(10L)).thenReturn(origenCaptor.getAllValues());
        when(ordenes.findById("OS-1")).thenReturn(Optional.of(orden));
        when(ventas.findById("V-1")).thenReturn(Optional.of(venta));
        var items = service.cargarContexto(factura).getItems();
        assertEquals(List.of("Servicio", "Servicio", "Bien", "Bien"), items.stream().map(FacturacionElectronicaService.FacturaItem::getTipo).toList());
        assertEquals(4, items.size());
        FacturaDetalleOrigen origenExistente = new FacturaDetalleOrigen();
        origenExistente.setFactura(factura);
        when(origenes.findFirstByOrdenDeServicioId("OS-1")).thenReturn(Optional.of(origenExistente));
        assertSame(factura, service.emitirParaOrden("OS-1"));
        verify(configuracion, times(1)).reservarSiguienteDian(any());
    }

    @Test
    void rechazaVentaDeOtroClienteAntesDeReservarNumero() {
        FacturaRepository facturas = mock(FacturaRepository.class);
        FacturaDetalleOrigenRepository origenes = mock(FacturaDetalleOrigenRepository.class);
        OrdenDeServicioRepository ordenes = mock(OrdenDeServicioRepository.class);
        VentaRepository ventas = mock(VentaRepository.class);
        FacturacionConfigService configuracion = mock(FacturacionConfigService.class);
        FacturacionElectronicaService service = new FacturacionElectronicaService(
                facturas, origenes, ordenes, ventas, mock(DianProperties.class), configuracion);
        Cliente clienteOrden = new Cliente();
        clienteOrden.setId(1L);
        Cliente clienteVenta = new Cliente();
        clienteVenta.setId(2L);
        OrdenDeServicio orden = new OrdenDeServicio();
        orden.setCliente(clienteOrden);
        Venta venta = new Venta();
        venta.setId("V-1");
        venta.setEstado("PAGADA");
        venta.setCliente(clienteVenta);
        when(ordenes.findByIdParaActualizacion("OS-1")).thenReturn(Optional.of(orden));
        when(ventas.findByOrdenDeServicioId("OS-1")).thenReturn(List.of(venta));

        assertThrows(IllegalStateException.class, () -> service.emitirParaOrden("OS-1"));
        verify(configuracion, never()).reservarSiguienteDian(any());
    }

    @Test
    void noGeneraDocumentoConDescuentoGlobalNoCalculado() {
        FacturaRepository facturas = mock(FacturaRepository.class);
        FacturaDetalleOrigenRepository origenes = mock(FacturaDetalleOrigenRepository.class);
        OrdenDeServicioRepository ordenes = mock(OrdenDeServicioRepository.class);
        VentaRepository ventas = mock(VentaRepository.class);
        FacturacionConfigService configuracion = mock(FacturacionConfigService.class);
        FacturacionElectronicaService service = new FacturacionElectronicaService(
                facturas, origenes, ordenes, ventas, mock(DianProperties.class), configuracion);
        Venta venta = new Venta();
        venta.setId("V-1");
        venta.setEstado("PAGADA");
        venta.setDescuento(new BigDecimal("10.00"));
        when(ventas.findByIdForUpdate("V-1")).thenReturn(Optional.of(venta));

        assertThrows(IllegalStateException.class, () -> service.emitirParaVentaDirecta("V-1"));
        verify(configuracion, never()).reservarSiguienteDian(any());
    }

    @Test
    void noGeneraDocumentoConDescuentoDeLineaNoCalculado() {
        FacturaRepository facturas = mock(FacturaRepository.class);
        FacturaDetalleOrigenRepository origenes = mock(FacturaDetalleOrigenRepository.class);
        OrdenDeServicioRepository ordenes = mock(OrdenDeServicioRepository.class);
        VentaRepository ventas = mock(VentaRepository.class);
        FacturacionConfigService configuracion = mock(FacturacionConfigService.class);
        FacturacionElectronicaService service = new FacturacionElectronicaService(
                facturas, origenes, ordenes, ventas, mock(DianProperties.class), configuracion);
        Venta venta = new Venta();
        venta.setId("V-1");
        venta.setEstado("PAGADA");
        VentaDetalle detalle = new VentaDetalle(venta, new Product(), 1, new BigDecimal("50.00"));
        detalle.setDescuento(new BigDecimal("10.00"));
        venta.setDetalles(List.of(detalle));
        when(ventas.findByIdForUpdate("V-1")).thenReturn(Optional.of(venta));

        assertThrows(IllegalStateException.class, () -> service.emitirParaVentaDirecta("V-1"));
        verify(configuracion, never()).reservarSiguienteDian(any());
    }
}