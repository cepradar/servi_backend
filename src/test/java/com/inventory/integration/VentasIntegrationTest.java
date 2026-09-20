package com.inventory.integration;

import com.inventory.dto.VentaDetalleRegistroDto;
import com.inventory.dto.VentaRegistroDto;
import com.inventory.model.*;
import com.inventory.repository.*;
import com.inventory.service.OrdenDeServicioService;
import com.inventory.service.VentasService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("local")
@Transactional
public class VentasIntegrationTest {

    @Autowired VentaRepository ventaRepository;
    @Autowired ProductRepository productRepository;
    @Autowired CategoryProductRepository categoryProductRepository;
    @Autowired UserRepository userRepository;
    @Autowired ClienteRepository clienteRepository;
    @Autowired SedeRepository sedeRepository;
    @Autowired UsuarioSedeRepository usuarioSedeRepository;
    @Autowired OrdenDeServicioRepository ordenDeServicioRepository;
    @Autowired ClienteElectrodomesticoRepository clienteElectrodomesticoRepository;
    @Autowired ServicioRepository servicioRepository;
    @Autowired OrdenDeServicioDetalleRepository ordenDeServicioDetalleRepository;
    @Autowired EventoRepository eventoRepository;
    @Autowired VentasService ventasService;
    @Autowired OrdenDeServicioService ordenDeServicioService;
    @Autowired RolesRepository rolesRepository;
    @Autowired CategoryClientRepository categoryClientRepository;
    @Autowired DocumentoTipoRepository documentoTipoRepository;

    @Test
    public void flujoCompleto_registrarVentaDesdeOrden_y_facturarAlEntregar() {
        // Preparar datos mínimos
        Sede sede = new Sede(); sede.setCodigoSede("IT1"); sede.setNombre("Sede IT1"); sede.setActivo(true);
        sede.setConsecutivoVentas(1); sedeRepository.save(sede);

        DocumentoTipo dt = new DocumentoTipo(); dt.setId("CC"); dt.setName("Cédula"); dt.setActivo(true);
        documentoTipoRepository.save(dt);

        CategoryClient category = new CategoryClient("PART", "PARTICULARES", true);
        categoryClientRepository.save(category);

        Cliente cliente = new Cliente(); cliente.setNit("99999"); cliente.setTipoDocumento(dt);
        cliente.setCategory(category);
        cliente.setNombre("Cliente"); cliente.setApellido("Prueba"); clienteRepository.save(cliente);

        Rol rol = new Rol("TECNICO"); rolesRepository.save(rol);
        User tecnico = new User(); tecnico.setUsername("tec1"); tecnico.setPassword("x"); tecnico.setRole(rol);
        userRepository.save(tecnico);

        UsuarioSede us = new UsuarioSede(); us.setUsuario(tecnico); us.setSede(sede); usuarioSedeRepository.save(us);

        CategoryProduct catp = new CategoryProduct("GEN", "General", "");
        categoryProductRepository.save(catp);
        Product prod = new Product(); prod.setId("PINT1"); prod.setName("ProdInt"); prod.setQuantity(10);
        prod.setCategory(catp);
        productRepository.save(prod);

        // Crear cliente_electrodomestico requerido por la orden
        ClienteElectrodomestico ce = new ClienteElectrodomestico();
        ce.setCliente(cliente);
        ce.setNumeroSerie("SN-TEST-001");
        clienteElectrodomesticoRepository.save(ce);

        // Crear orden
        OrdenDeServicio orden = new OrdenDeServicio();
        orden.setId("IT1-O-000001");
        orden.setSede(sede);
        orden.setCliente(cliente);
        orden.setClienteElectrodomestico(ce);
        orden.setTipoServicio("REPARACION");
        // Estado inicial de la orden (creada)
        Evento estadoInit = eventoRepository.findById("SOC").orElseThrow(() -> new IllegalStateException("Evento SOC no inicializado"));
        orden.setEstado(estadoInit);
        orden.setDescripcionProblema("Prueba flujo");
        orden.setUsuario(tecnico);
        ordenDeServicioRepository.save(orden);

        // Añadir detalle de servicio reparado para permitir entrega
        Servicio servicioItem = new Servicio(); servicioItem.setCodigo("SRV-TEST"); servicioItem.setNombre("Reparación prueba"); servicioRepository.save(servicioItem);
        OrdenDeServicioDetalle detalle = new OrdenDeServicioDetalle();
        detalle.setId(orden.getId() + "-1");
        detalle.setOrdenDeServicio(orden);
        detalle.setServicio(servicioItem);
        detalle.setRegServicio(1);
        detalle.setCantidad(1);
        detalle.setReparado(true);
        detalle.setActivo(true);
        ordenDeServicioDetalleRepository.save(detalle);

        // Registrar venta desde orden
        VentaRegistroDto dto = new VentaRegistroDto();
        dto.setCodigoSede(sede.getCodigoSede());
        dto.setUsuarioUsername(tecnico.getUsername());
        dto.setClienteId(cliente.getNit());
        dto.setClienteTipoDocumento(cliente.getTipoDocumentoId());
        dto.setOrdenDeServicioId(orden.getId());
        VentaDetalleRegistroDto d = new VentaDetalleRegistroDto();
        d.setProductId(prod.getId()); d.setCantidad(2); d.setPrecioUnitario(new BigDecimal("100"));
        dto.setDetalles(List.of(d));

        var ventaDto = ventasService.registrarVenta(dto);
        assertNotNull(ventaDto);
        assertEquals(ventaDto.getOrdenDeServicioId(), orden.getId());
        List<Venta> ventas = ventaRepository.findByOrdenDeServicioId(orden.getId());
        assertFalse(ventas.isEmpty());
        assertEquals("ABIERTA", ventas.get(0).getEstado());

        // Confirmar pago antes de entregar la orden
        ventasService.pagarVenta(ventas.get(0).getId());

        // Entregar orden (debe facturar ventas asociadas)
        ordenDeServicioService.entregarOrden(orden.getId(), tecnico.getUsername());

        List<Venta> ventasPost = ventaRepository.findByOrdenDeServicioId(orden.getId());
        assertFalse(ventasPost.isEmpty());
        assertEquals("FACTURADA", ventasPost.get(0).getEstado());
    }
}
