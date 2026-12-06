package com.inventory.service;

import com.inventory.dto.VentaDetalleRegistroDto;
import com.inventory.dto.VentaRegistroDto;
import com.inventory.model.*;
import com.inventory.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class VentasServiceTest {

    @Mock VentaRepository ventaRepository;
    @Mock ProductRepository productRepository;
    @Mock UserRepository userRepository;
    @Mock ClienteRepository clienteRepository;
    @Mock AuditoriaService auditoriaService;
    @Mock VentaDetalleRepository ventaDetalleRepository;
    @Mock OrdenDeServicioRepository ordenDeServicioRepository;
    @Mock SedeRepository sedeRepository;
    @Mock UsuarioSedeRepository usuarioSedeRepository;

    @InjectMocks
    VentasService ventasService;

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    private void authenticateTechnician() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "tec1", null, List.of(new SimpleGrantedAuthority("ROLE_TECNICO"), new SimpleGrantedAuthority("sales.create"))));
    }

    private User makeUser(String username) {
        User u = new User();
        u.setUsername(username);
        u.setFirstName("Test");
        u.setLastName("User");
        return u;
    }

    private Cliente makeCliente() {
        Cliente c = new Cliente();
        c.setId(1L);
        c.setNit("12345");
        DocumentoTipo dt = new DocumentoTipo();
        dt.setId("CC");
        dt.setName("Cédula");
        dt.setActivo(true);
        c.setTipoDocumento(dt);
        c.setNombre("Juan");
        c.setApellido("Perez");
        return c;
    }

    private Sede makeSede(String codigo) {
        Sede s = new Sede();
        s.setCodigoSede(codigo);
        s.setActivo(true);
        s.setConsecutivoVentas(5);
        s.setPrefijoCodigoVenta("V");
        return s;
    }

    private Product makeProduct(String id, int qty) {
        Product p = new Product();
        p.setId(id);
        p.setName("Prod");
        p.setQuantity(qty);
        return p;
    }

    private OrdenDeServicio makeOrden(String id, boolean entregado) {
        OrdenDeServicio o = new OrdenDeServicio();
        o.setId(id);
        o.setEntregado(entregado);
        return o;
    }

    @Test
    public void registrarVenta_creaVentaDesdeOrden_siNoExisteAbierta() {
        String ordenId = "O-001";
        when(usuarioSedeRepository.existsByUsuarioUsernameAndCodigoSede("u1", "S1")).thenReturn(true);
        when(userRepository.findById("u1")).thenReturn(Optional.of(makeUser("u1")));
        when(clienteRepository.findByNit("12345")).thenReturn(List.of(makeCliente()));
        when(sedeRepository.findByCodigoSedeParaActualizacion("S1")).thenReturn(Optional.of(makeSede("S1")));
        when(ordenDeServicioRepository.findByIdParaActualizacion(ordenId)).thenReturn(Optional.of(makeOrden(ordenId, false)));
        when(ventaRepository.findOpenVentasByOrdenDeServicioId(ordenId)).thenReturn(List.of());
        when(ventaRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Product prod = makeProduct("P1", 10);
        when(productRepository.findById("P1")).thenReturn(Optional.of(prod));
        when(productRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        VentaRegistroDto dto = new VentaRegistroDto();
        dto.setCodigoSede("S1");
        dto.setUsuarioUsername("u1");
        dto.setClienteId("12345");
        dto.setOrdenDeServicioId(ordenId);
        VentaDetalleRegistroDto d = new VentaDetalleRegistroDto();
        d.setProductId("P1"); d.setCantidad(2); d.setPrecioUnitario(new BigDecimal("100"));
        dto.setDetalles(List.of(d));

        var result = ventasService.registrarVenta(dto);
        assertNotNull(result);
        assertEquals("ABIERTA", result.getEstado());
        // producto disminuyó
        assertEquals(8, prod.getQuantity());
        verify(productRepository).save(prod);
        verify(ventaRepository, atLeastOnce()).save(any());
    }

    @Test
    public void registrarVenta_anexaDetalles_aVentaExistente() {
        String ordenId = "O-002";
        when(usuarioSedeRepository.existsByUsuarioUsernameAndCodigoSede("u2", "S2")).thenReturn(true);
        when(userRepository.findById("u2")).thenReturn(Optional.of(makeUser("u2")));
        when(clienteRepository.findByNit("12345")).thenReturn(List.of(makeCliente()));
        when(sedeRepository.findByCodigoSedeParaActualizacion("S2")).thenReturn(Optional.of(makeSede("S2")));
        when(ordenDeServicioRepository.findByIdParaActualizacion(ordenId)).thenReturn(Optional.of(makeOrden(ordenId, false)));

        Venta existing = new Venta();
        existing.setId("S2-V-000001");
        existing.setDetalles(new java.util.ArrayList<>());
        existing.setEstado("ABIERTA");
        existing.setUsuario(makeUser("u2"));
        existing.setCliente(makeCliente());
        existing.setSede(makeSede("S2"));
        when(ventaRepository.findOpenVentasByOrdenDeServicioId(ordenId)).thenReturn(List.of(existing));
        when(ventaRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        Product prod = makeProduct("P2", 5);
        when(productRepository.findById("P2")).thenReturn(Optional.of(prod));
        when(productRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        VentaRegistroDto dto = new VentaRegistroDto();
        dto.setCodigoSede("S2");
        dto.setUsuarioUsername("u2");
        dto.setClienteId("12345");
        dto.setOrdenDeServicioId(ordenId);
        VentaDetalleRegistroDto d = new VentaDetalleRegistroDto();
        d.setProductId("P2"); d.setCantidad(1); d.setPrecioUnitario(new BigDecimal("50"));
        dto.setDetalles(List.of(d));

        var before = existing.getDetalles().size();
        var result = ventasService.registrarVenta(dto);
        assertNotNull(result);
        // debería haber aumentado el número de detalles
        assertTrue(result.getDetalles().size() > before);
        verify(ventaRepository, atLeastOnce()).save(existing);
    }

    @Test
    public void registrarVenta_rechaza_siOrdenEntregada() {
        String ordenId = "O-003";
        when(usuarioSedeRepository.existsByUsuarioUsernameAndCodigoSede("u3", "S3")).thenReturn(true);
        when(userRepository.findById("u3")).thenReturn(Optional.of(makeUser("u3")));
        when(clienteRepository.findByNit("12345")).thenReturn(List.of(makeCliente()));
        when(sedeRepository.findByCodigoSedeParaActualizacion("S3")).thenReturn(Optional.of(makeSede("S3")));
        when(ordenDeServicioRepository.findByIdParaActualizacion(ordenId)).thenReturn(Optional.of(makeOrden(ordenId, true)));

        VentaRegistroDto dto = new VentaRegistroDto();
        dto.setCodigoSede("S3");
        dto.setUsuarioUsername("u3");
        dto.setClienteId("12345");
        dto.setOrdenDeServicioId(ordenId);
        VentaDetalleRegistroDto d = new VentaDetalleRegistroDto();
        d.setProductId("PX"); d.setCantidad(1); d.setPrecioUnitario(new BigDecimal("10"));
        dto.setDetalles(List.of(d));

        assertThrows(RuntimeException.class, () -> ventasService.registrarVenta(dto));
    }

    @Test
    public void facturarVentaPorOrden_marcaVentasComoFacturada() {
        String ordenId = "O-004";
        Venta v = new Venta(); v.setId("V-1"); v.setEstado("PAGADA");
        when(ventaRepository.findByOrdenDeServicioId(ordenId)).thenReturn(List.of(v));
        when(ventaRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ventasService.facturarVentaPorOrden(ordenId, "uadmin");
        assertEquals("FACTURADA", v.getEstado());
        verify(ventaRepository).save(v);
    }

    @Test
    void filtrosDeTecnicoUsanConsultasLimitadasAlUsuario() {
        LocalDateTime inicio = LocalDateTime.of(2026, 1, 1, 0, 0);
        LocalDateTime fin = inicio.plusDays(1);
        when(productRepository.findById("P1")).thenReturn(Optional.of(makeProduct("P1", 1)));

        assertTrue(ventasService.obtenerVentasProductoUsuario("P1", "tecnico-1").isEmpty());
        assertTrue(ventasService.obtenerVentasEnRangoUsuario(inicio, fin, "tecnico-1").isEmpty());
        assertTrue(ventasService.obtenerVentasPorCompradorUsuario("cliente", "tecnico-1").isEmpty());
        assertEquals(BigDecimal.ZERO, ventasService.obtenerTotalVentasEnRangoUsuario(inicio, fin, "tecnico-1"));

        verify(ventaRepository).findVentasByProductIdAndUsername("P1", "tecnico-1");
        verify(ventaRepository, times(2)).findVentasByFechaRangoAndUsername(inicio, fin, "tecnico-1");
        verify(ventaRepository).findVentasByNombreCompradorAndUsername("cliente", "tecnico-1");
        verify(ventaRepository, never()).findVentasByFechaRango(any(), any());
    }

    @Test
    void tecnicoNoPuedePagarVentaDeOrdenAsignadaAOtro() {
        authenticateTechnician();
        Venta venta = new Venta();
        venta.setId("V1");
        venta.setEstado("ABIERTA");
        venta.setOrdenDeServicioId("O1");
        OrdenDeServicio orden = makeOrden("O1", false);
        orden.setTecnicoAsignado(makeUser("tec2"));
        when(ventaRepository.findByIdForUpdate("V1")).thenReturn(Optional.of(venta));
        when(ordenDeServicioRepository.findById("O1")).thenReturn(Optional.of(orden));

        assertThrows(AccessDeniedException.class, () -> ventasService.pagarVenta("V1"));
        assertEquals("ABIERTA", venta.getEstado());
        verify(ventaRepository, never()).save(any());
    }

    @Test
    void tecnicoNoPuedePagarVentaSinOrdenDeOtroUsuario() {
        authenticateTechnician();
        Venta venta = new Venta();
        venta.setEstado("ABIERTA");
        venta.setUsuario(makeUser("tec2"));
        when(ventaRepository.findByIdForUpdate("V1")).thenReturn(Optional.of(venta));

        assertThrows(AccessDeniedException.class, () -> ventasService.pagarVenta("V1"));
        verify(ventaRepository, never()).save(any());
    }

    @Test
    void servicioNoPermitePagarSinAutorizacion() {
        assertThrows(AccessDeniedException.class, () -> ventasService.pagarVenta("V1"));
        verify(ventaRepository, never()).findByIdForUpdate(any());
    }

    @Test
    void nequiNoPuedeConfirmarseComoPagoLocal() {
        authenticateTechnician();
        Venta venta = new Venta();
        venta.setId("V1");
        venta.setEstado("ABIERTA");
        venta.setUsuario(makeUser("tec1"));
        when(ventaRepository.findByIdForUpdate("V1")).thenReturn(Optional.of(venta));

        assertThrows(IllegalArgumentException.class, () -> ventasService.pagarVenta("V1", "NEQUI"));
        assertEquals("ABIERTA", venta.getEstado());
        verify(ventaRepository, never()).save(venta);
    }

    @Test
    void tecnicoPuedePagarVentaDeOrdenActualmenteAsignadaAunqueLaCreoOtro() {
        authenticateTechnician();
        Venta venta = new Venta();
        venta.setId("V1");
        venta.setEstado("ABIERTA");
        venta.setUsuario(makeUser("tec2"));
        venta.setOrdenDeServicioId("O1");
        OrdenDeServicio orden = makeOrden("O1", false);
        orden.setTecnicoAsignado(makeUser("tec1"));
        when(ventaRepository.findByIdForUpdate("V1")).thenReturn(Optional.of(venta));
        when(ordenDeServicioRepository.findById("O1")).thenReturn(Optional.of(orden));
        when(ventaRepository.save(venta)).thenReturn(venta);

        assertEquals("PAGADA", ventasService.pagarVenta("V1", "EFECTIVO").getEstado());
        verify(ventaRepository).save(venta);
    }
}
