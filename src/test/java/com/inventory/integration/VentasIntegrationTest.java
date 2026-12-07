package com.inventory.integration;

import com.inventory.dto.VentaDetalleRegistroDto;
import com.inventory.dto.VentaRegistroDto;
import com.inventory.model.*;
import com.inventory.repository.*;
import com.inventory.service.OrdenDeServicioService;
import com.inventory.service.VentasService;
import com.inventory.service.FacturacionElectronicaService;
import com.inventory.service.DocumentoGeneradorService;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.test.context.support.WithMockUser;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class VentasIntegrationTest {

    @Autowired VentaRepository ventaRepository;
    @Autowired ProductRepository productRepository;
    @Autowired CategoryProductRepository categoryProductRepository;
    @Autowired UserRepository userRepository;
    @Autowired ClienteRepository clienteRepository;
    @Autowired SedeRepository sedeRepository;
    @Autowired EnvaseFacturacionRepository envaseFacturacionRepository;
    @Autowired UsuarioSedeRepository usuarioSedeRepository;
    @Autowired OrdenDeServicioRepository ordenDeServicioRepository;
    @Autowired ClienteElectrodomesticoRepository clienteElectrodomesticoRepository;
    @Autowired ServicioRepository servicioRepository;
    @Autowired CategoriaServicioRepository categoriaServicioRepository;
    @Autowired OrdenDeServicioDetalleRepository ordenDeServicioDetalleRepository;
    @Autowired EventoRepository eventoRepository;
    @Autowired VentasService ventasService;
    @Autowired OrdenDeServicioService ordenDeServicioService;
    @Autowired RolesRepository rolesRepository;
    @Autowired CategoryClientRepository categoryClientRepository;
    @Autowired DocumentoTipoRepository documentoTipoRepository;
    @Autowired FacturacionElectronicaService facturacionElectronicaService;
    @Autowired DocumentoGeneradorService documentoGeneradorService;
    @Autowired EntityManager entityManager;
    @Autowired MockMvc mockMvc;

    @Test
    @WithMockUser(username = "tec1", authorities = {"ROLE_TECNICO", "sales.create"})
    public void flujoCompleto_registrarVentaDesdeOrden_y_facturarAlEntregar() throws Exception {
        // Preparar datos mínimos
        EnvaseFacturacion envase = new EnvaseFacturacion();
        envase.setCodigo("INT-TEST"); envase.setNombre("Envase integración");
        envase.setRazonSocial("SERVI PRADA"); envase.setNit("900000000");
        envase.setDireccion("Calle 1"); envase.setCiudad("Barranquilla");
        envase.setResponsabilidadFiscal("R-99-PN"); envase.setPrefijo("SETT");
        envase.setConsecutivo(0); envase.setRangoDesde(1); envase.setRangoHasta(1000);
        envase.setResolucionNumero("18764000000000"); envase.setResolucionFecha(java.time.LocalDate.now());
        envase.setVigenciaDesde(java.time.LocalDate.now().minusDays(1));
        envase.setVigenciaHasta(java.time.LocalDate.now().plusYears(1));
        envase.setVigenciaMeses(12); envase.setClaveTecnica("CLAVE-TEST");
        envaseFacturacionRepository.save(envase);
        Sede sede = new Sede(); sede.setCodigoSede("IT1"); sede.setNombre("Sede IT1"); sede.setActivo(true);
        sede.setConsecutivoVentas(1); sede.setEnvaseFacturacion(envase); sedeRepository.save(sede);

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
        orden.setTecnicoAsignado(tecnico);
        ordenDeServicioRepository.save(orden);

        // Añadir detalle de servicio reparado para permitir entrega
        Servicio servicioItem = new Servicio();
        servicioItem.setCodigo("SRV-TEST");
        servicioItem.setNombre("Reparación prueba");
        servicioItem.setCategoria(categoriaServicioRepository.findByNombreIgnoreCase("REPARACION").orElseThrow());
        servicioRepository.save(servicioItem);
        OrdenDeServicioDetalle detalle = new OrdenDeServicioDetalle();
        detalle.setId(orden.getId() + "-1");
        detalle.setOrdenDeServicio(orden);
        detalle.setServicio(servicioItem);
        detalle.setRegServicio(1);
        detalle.setCantidad(1);
        detalle.setPrecioUnitario(new BigDecimal("40.00"));
        detalle.setReparado(true);
        detalle.setActivo(true);
        ordenDeServicioDetalleRepository.save(detalle);
        entityManager.flush();
        entityManager.clear();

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

        // Confirmar pago completo de la orden antes de entregarla.
        ordenDeServicioService.confirmarPagoOrden(orden.getId(), "TRANSFERENCIA", tecnico.getUsername(), false);

        // Entregar orden (debe facturar ventas asociadas)
        ordenDeServicioService.entregarOrden(orden.getId(), tecnico.getUsername(), false);

        List<Venta> ventasPost = ventaRepository.findByOrdenDeServicioId(orden.getId());
            assertFalse(ventasPost.isEmpty());
            assertEquals("FACTURADA", ventasPost.get(0).getEstado());
        assertTrue(facturacionElectronicaService.buscarPorOrden(orden.getId()).isEmpty());
        facturacionElectronicaService.emitirParaOrden(orden.getId());

        entityManager.flush();
        entityManager.clear();
        Factura factura = facturacionElectronicaService.buscarPorOrden(orden.getId()).orElseThrow();
        assertEquals(new BigDecimal("240.00"), factura.getTotal());
        assertNull(factura.getCufe());
        var contexto = facturacionElectronicaService.cargarContexto(factura);
        assertEquals(2, contexto.getItems().size());
        assertEquals(List.of("Servicio", "Bien"), contexto.getItems().stream()
            .map(FacturacionElectronicaService.FacturaItem::getTipo).toList());
        assertEquals(ventasPost.get(0).getId(), contexto.getVentas().get(0).getId());
        byte[] pdf = documentoGeneradorService.generarFacturaElectronica(factura);
        PdfReader reader = new PdfReader(pdf);
        String text = new PdfTextExtractor(reader).getTextFromPage(1);
        assertTrue(text.contains("Reparación prueba"));
        assertTrue(text.contains("ProdInt"));
        assertTrue(text.contains("DOCUMENTO INTERNO NO VALIDADO"));
        reader.close();

        VentaRegistroDto ventaDirecta = new VentaRegistroDto();
        ventaDirecta.setCodigoSede(sede.getCodigoSede());
        ventaDirecta.setUsuarioUsername(tecnico.getUsername());
        ventaDirecta.setClienteId(cliente.getNit());
        ventaDirecta.setClienteTipoDocumento(cliente.getTipoDocumentoId());
        ventaDirecta.setFormaPago("EFECTIVO");
        ventaDirecta.setDetalles(List.of(d));
        var directa = ventasService.registrarVenta(ventaDirecta);
        assertEquals("PAGADA", directa.getEstado());
        facturacionElectronicaService.emitirParaVentaDirecta(directa.getId());
        byte[] documentoBase = documentoGeneradorService.generarDocumentoVenta(directa.getId());
        PdfReader baseReader = new PdfReader(documentoBase);
        assertTrue(new PdfTextExtractor(baseReader).getTextFromPage(1).contains("DOCUMENTO INTERNO"));
        baseReader.close();
        byte[] pdfDirecto = documentoGeneradorService.generarFactura(directa.getId());
        entityManager.flush();
        entityManager.clear();
        Factura facturaDirecta = facturacionElectronicaService.buscarPorVenta(directa.getId()).orElseThrow();
        assertEquals(Factura.ORIGEN_VENTA_DIRECTA, facturaDirecta.getTipoOrigen());
        assertEquals(new BigDecimal("200.00"), facturaDirecta.getTotal());
        assertEquals("FACTURADA", ventaRepository.findById(directa.getId()).orElseThrow().getEstado());
        PdfReader directReader = new PdfReader(pdfDirecto);
        assertTrue(new PdfTextExtractor(directReader).getTextFromPage(1).contains("ProdInt"));
        directReader.close();
        String pdfUrl = "/api/facturas/pdf/" + directa.getId();
        mockMvc.perform(get(pdfUrl).with(user("tec1").authorities(
                new SimpleGrantedAuthority("ROLE_TECNICO"), new SimpleGrantedAuthority("sales.invoice.pdf"))))
            .andExpect(status().isOk()).andExpect(content().contentType(MediaType.APPLICATION_PDF));
        mockMvc.perform(get(pdfUrl).with(user("otro").authorities(
                new SimpleGrantedAuthority("ROLE_TECNICO"), new SimpleGrantedAuthority("sales.invoice.pdf"))))
            .andExpect(status().isOk()).andExpect(content().contentType(MediaType.APPLICATION_PDF));
        mockMvc.perform(get(pdfUrl).with(user("tec1").authorities(new SimpleGrantedAuthority("ROLE_TECNICO"))))
            .andExpect(status().isForbidden());
        mockMvc.perform(get(pdfUrl).with(user("cliente").authorities(
                new SimpleGrantedAuthority("ROLE_CLIENTE"), new SimpleGrantedAuthority("sales.invoice.pdf"))))
            .andExpect(status().isOk()).andExpect(content().contentType(MediaType.APPLICATION_PDF));

        OrdenDeServicio ordenSoloServicio = new OrdenDeServicio();
        ordenSoloServicio.setId("IT1-O-000002");
        ordenSoloServicio.setSede(sedeRepository.findById("IT1").orElseThrow());
        ordenSoloServicio.setCliente(clienteRepository.findById(cliente.getId()).orElseThrow());
        ordenSoloServicio.setClienteElectrodomestico(clienteElectrodomesticoRepository.findById(ce.getId()).orElseThrow());
        ordenSoloServicio.setTipoServicio("REPARACION");
        ordenSoloServicio.setEstado(eventoRepository.findById("SOC").orElseThrow());
        ordenSoloServicio.setDescripcionProblema("Prueba de servicio");
        ordenSoloServicio.setUsuario(userRepository.findById("tec1").orElseThrow());
        ordenSoloServicio.setTecnicoAsignado(userRepository.findById("tec1").orElseThrow());
        ordenDeServicioRepository.save(ordenSoloServicio);
        OrdenDeServicioDetalle detalleSoloServicio = new OrdenDeServicioDetalle();
        detalleSoloServicio.setId("IT1-O-000002-1");
        detalleSoloServicio.setOrdenDeServicio(ordenSoloServicio);
        detalleSoloServicio.setServicio(servicioRepository.findById(servicioItem.getId()).orElseThrow());
        detalleSoloServicio.setPrecioUnitario(new BigDecimal("55.00"));
        detalleSoloServicio.setReparado(true);
        ordenDeServicioDetalleRepository.save(detalleSoloServicio);
        entityManager.flush();
        entityManager.clear();
        byte[] documentoOrdenCreada = documentoGeneradorService.generarOrdenServicio("IT1-O-000002");
        PdfReader ordenCreadaReader = new PdfReader(documentoOrdenCreada);
        assertTrue(new PdfTextExtractor(ordenCreadaReader).getTextFromPage(1).contains("Estado: CREADA"));
        ordenCreadaReader.close();
        ordenDeServicioService.confirmarPagoOrden("IT1-O-000002", "EFECTIVO", "tec1", false);
        ordenDeServicioService.entregarOrden("IT1-O-000002", "tec1", false);
        facturacionElectronicaService.emitirParaOrden("IT1-O-000002");
        entityManager.flush();
        entityManager.clear();
        Factura facturaServicio = facturacionElectronicaService.buscarPorOrden("IT1-O-000002").orElseThrow();
        assertEquals(Factura.ORIGEN_OS_PURO, facturaServicio.getTipoOrigen());
        assertEquals(new BigDecimal("55.00"), facturaServicio.getTotal());
        assertEquals(1, facturacionElectronicaService.cargarContexto(facturaServicio).getItems().size());
        byte[] documentoOrdenFacturada = documentoGeneradorService.generarOrdenServicio("IT1-O-000002");
        PdfReader ordenFacturadaReader = new PdfReader(documentoOrdenFacturada);
        assertTrue(new PdfTextExtractor(ordenFacturadaReader).getTextFromPage(1).contains("CERRADA - PAGADA"));
        ordenFacturadaReader.close();
        var tecnicoConLectura = user("tec1").authorities(
            new SimpleGrantedAuthority("ROLE_TECNICO"), new SimpleGrantedAuthority("invoices.read"));
        var otroTecnico = user("otro").authorities(
            new SimpleGrantedAuthority("ROLE_TECNICO"), new SimpleGrantedAuthority("invoices.read"));
        mockMvc.perform(get("/api/facturacion").with(tecnicoConLectura))
            .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(3));
        mockMvc.perform(get("/api/facturacion").with(otroTecnico))
            .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/api/facturacion/" + facturaDirecta.getId() + "/pdf").with(tecnicoConLectura))
            .andExpect(status().isOk()).andExpect(content().contentType(MediaType.APPLICATION_PDF));
        mockMvc.perform(get("/api/facturacion/" + facturaDirecta.getId() + "/pdf").with(otroTecnico))
            .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/facturacion/" + facturaServicio.getId() + "/logs").with(otroTecnico))
            .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/facturacion").with(user("cliente").authorities(
                new SimpleGrantedAuthority("ROLE_CLIENTE"), new SimpleGrantedAuthority("invoices.read"))))
            .andExpect(status().isForbidden());
    }
}
