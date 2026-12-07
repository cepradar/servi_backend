package com.inventory.controller;

import com.inventory.dto.RegisterRequest;
import com.inventory.dto.OrdenDeServicioDto;
import com.inventory.dto.VentaDto;
import com.inventory.service.OrdenDeServicioService;
import com.inventory.service.DocumentoGeneradorService;
import com.inventory.service.VentasService;
import com.inventory.service.UsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;
import java.time.LocalDateTime;
import java.math.BigDecimal;
import org.springframework.web.multipart.MultipartFile;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.anyString;
import org.springframework.test.util.ReflectionTestUtils;

class SecurityAuthorizationTest {

    @Test
    void registerUserExigeRolAdministrador() throws NoSuchMethodException {
        PreAuthorize authorization = UserController.class
                .getMethod("registerUser", RegisterRequest.class)
                .getAnnotation(PreAuthorize.class);

        assertNotNull(authorization);
        assertEquals("hasRole('ADMIN')", authorization.value());
    }

    @Test
    void generarDocumentoDeVentaRequierePermisoExistente() throws NoSuchMethodException {
        PreAuthorize facturaPdf = FacturaController.class
                .getMethod("generarFactura", String.class)
                .getAnnotation(PreAuthorize.class);
        PreAuthorize reciboPdf = FacturaController.class
            .getMethod("generarDocumentoBaseVenta", String.class)
            .getAnnotation(PreAuthorize.class);
        PreAuthorize envioCorreo = FacturaController.class
            .getMethod("enviarDocumentoBaseVenta", String.class, java.util.Map.class,
                org.springframework.security.core.Authentication.class)
            .getAnnotation(PreAuthorize.class);

        assertNotNull(facturaPdf);
        assertNotNull(reciboPdf);
        assertNotNull(envioCorreo);
        assertEquals("hasAuthority('sales.invoice.pdf')", facturaPdf.value());
        assertEquals("hasAuthority('sales.invoice.pdf')", reciboPdf.value());
        assertEquals("hasAuthority('sales.invoice.pdf') and hasAnyRole('ADMIN', 'TECNICO')",
            envioCorreo.value());
    }

    @Test
    void imageManagementUsesExistingProductReadAndUpdatePermissions() throws NoSuchMethodException {
        PreAuthorize upload = ProductImageController.class
                .getMethod("upload", String.class, MultipartFile.class)
                .getAnnotation(PreAuthorize.class);
        PreAuthorize read = ProductImageController.class
                .getMethod("get", String.class)
                .getAnnotation(PreAuthorize.class);
        PreAuthorize delete = ProductImageController.class
                .getMethod("delete", String.class)
                .getAnnotation(PreAuthorize.class);

        assertNotNull(upload);
        assertNotNull(read);
        assertNotNull(delete);
        assertEquals("hasAnyAuthority('inventory.update','products.update')", upload.value());
        assertEquals("hasAnyAuthority('inventory.read','products.read')", read.value());
        assertEquals("hasAnyAuthority('inventory.update','products.update')", delete.value());
    }

    @Test
    void checkoutRequiresTheEcommercePermission() throws NoSuchMethodException {
        PreAuthorize authorization = VentasController.class
                .getMethod("checkout", com.inventory.dto.CheckoutRequest.class,
                        org.springframework.security.core.Authentication.class)
                .getAnnotation(PreAuthorize.class);

        assertNotNull(authorization);
        assertEquals("hasAuthority('ecommerce.read')", authorization.value());
    }

    @Test
    void purchaseHistoryRequiresTheEcommercePermission() throws NoSuchMethodException {
        PreAuthorize authorization = VentasController.class
                .getMethod("obtenerComprasPropias",
                        org.springframework.security.core.Authentication.class)
                .getAnnotation(PreAuthorize.class);

        assertNotNull(authorization);
        assertEquals("hasAuthority('ecommerce.read')", authorization.value());
    }

    @Test
    void asignarTecnicoRequierePermisoDeAsignacionYRolAdministrador() throws NoSuchMethodException {
        PreAuthorize authorization = OrdenDeServicioController.class
                .getMethod("asignarTecnico", String.class, java.util.Map.class,
                        org.springframework.security.core.Authentication.class)
                .getAnnotation(PreAuthorize.class);

        assertNotNull(authorization);
        assertEquals("hasAuthority('orders.assign_tech') and hasRole('ADMIN')", authorization.value());
    }

        @Test
        void pdfDeOrdenRequiereSuPermisoEspecifico() throws NoSuchMethodException {
        PreAuthorize descargar = OrdenDeServicioController.class
            .getMethod("descargarPdf", String.class,
                org.springframework.security.core.Authentication.class)
            .getAnnotation(PreAuthorize.class);
        PreAuthorize enviar = OrdenDeServicioController.class
            .getMethod("enviarPdfOrden", String.class, java.util.Map.class,
                org.springframework.security.core.Authentication.class)
            .getAnnotation(PreAuthorize.class);

        assertNotNull(descargar);
        assertNotNull(enviar);
        assertEquals("hasAuthority('orders.pdf')", descargar.value());
        assertEquals("hasAuthority('orders.pdf')", enviar.value());
        }

    @Test
    void clientCannotReadAnotherUsersProfilePicture() {
        UsuarioService userService = mock(UsuarioService.class);
        UserController controller = new UserController();
        ReflectionTestUtils.setField(controller, "userService", userService);

        var response = controller.getProfilePicture("other@example.test", authentication("buyer@example.test", "CLIENTE"));

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        verify(userService, never()).getProfilePicture(anyString());
    }

    @Test
    void tecnicoPuedeImprimirVentaVisibleAsociadaAOtroUsuario() throws Exception {
        DocumentoGeneradorService generator = mock(DocumentoGeneradorService.class);
        VentasService salesService = mock(VentasService.class);
        FacturaController controller = new FacturaController(generator, salesService,
            mock(com.inventory.service.EmailDeliveryService.class));
        byte[] pdf = {1, 2, 3};
        when(generator.generarDocumentoVenta("venta-1")).thenReturn(pdf);

        var response = controller.generarDocumentoBaseVenta("venta-1");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertArrayEquals(pdf, (byte[]) response.getBody());
        verify(salesService, never()).obtenerVentaPorId("venta-1");
    }

    @Test
    void administradorPuedeDescargarCualquierVenta() throws Exception {
        DocumentoGeneradorService generator = mock(DocumentoGeneradorService.class);
        VentasService salesService = mock(VentasService.class);
        FacturaController controller = new FacturaController(generator, salesService,
            mock(com.inventory.service.EmailDeliveryService.class));
        byte[] pdf = {1, 2, 3};
        when(generator.generarFactura("venta-1")).thenReturn(pdf);

        var response = controller.generarFactura("venta-1");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertArrayEquals(pdf, (byte[]) response.getBody());
        verify(salesService, never()).obtenerVentaPorId("venta-1");
    }

    @Test
    void tecnicoVeTodasLasVentasDelListadoPeroConservaFiltrosPersonales() {
        VentasService service = mock(VentasService.class);
        VentasController controller = new VentasController();
        ReflectionTestUtils.setField(controller, "ventasService", service);
        var tecnico = authentication("tecnico-1", "TECNICO");
        when(service.obtenerTodasVentas()).thenReturn(List.of(new VentaDto(), new VentaDto()));
        var lista = controller.obtenerTodasVentas(tecnico);
        assertEquals(2, lista.getBody().size());
        verify(service).obtenerTodasVentas();
        verify(service, never()).obtenerVentasUsuario("tecnico-1");

        var inicio = LocalDateTime.of(2026, 1, 1, 0, 0);
        var fin = inicio.plusDays(1);
        when(service.obtenerTotalVentasEnRangoUsuario(inicio, fin, "tecnico-1")).thenReturn(BigDecimal.ZERO);

        controller.obtenerVentasProducto("P1", tecnico);
        controller.obtenerVentasEnRango(inicio, fin, tecnico);
        controller.obtenerVentasPorComprador("cliente", tecnico);
        controller.obtenerTotalVentasEnRango(inicio, fin, tecnico);

        verify(service).obtenerVentasProductoUsuario("P1", "tecnico-1");
        verify(service).obtenerVentasEnRangoUsuario(inicio, fin, "tecnico-1");
        verify(service).obtenerVentasPorCompradorUsuario("cliente", "tecnico-1");
        verify(service).obtenerTotalVentasEnRangoUsuario(inicio, fin, "tecnico-1");
        verify(service, never()).obtenerVentasProducto("P1");
        verify(service, never()).obtenerVentasEnRango(inicio, fin);
        verify(service, never()).obtenerVentasPorComprador("cliente");
        verify(service, never()).obtenerTotalVentasEnRango(inicio, fin);
    }

    @Test
    void tecnicoVeTodasLasOrdenesDelListadoGeneral() {
        OrdenDeServicioService service = mock(OrdenDeServicioService.class);
        OrdenDeServicioController controller = new OrdenDeServicioController();
        ReflectionTestUtils.setField(controller, "service", service);
        when(service.obtenerTodosServicios()).thenReturn(List.of(new OrdenDeServicioDto(), new OrdenDeServicioDto()));

        var response = controller.listar(authentication("tecnico-1", "TECNICO"));

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(2, ((List<?>) response.getBody()).size());
        verify(service).obtenerTodosServicios();
    }

    @Test
    void administradorConservaConsultasGlobalesDeVentas() {
        VentasService service = mock(VentasService.class);
        VentasController controller = new VentasController();
        ReflectionTestUtils.setField(controller, "ventasService", service);
        var admin = authentication("admin", "ADMIN");
        var inicio = LocalDateTime.of(2026, 1, 1, 0, 0);
        var fin = inicio.plusDays(1);
        when(service.obtenerTotalVentasEnRango(inicio, fin)).thenReturn(BigDecimal.ZERO);

        controller.obtenerVentasProducto("P1", admin);
        controller.obtenerVentasEnRango(inicio, fin, admin);
        controller.obtenerVentasPorComprador("cliente", admin);
        controller.obtenerTotalVentasEnRango(inicio, fin, admin);

        verify(service).obtenerVentasProducto("P1");
        verify(service).obtenerVentasEnRango(inicio, fin);
        verify(service).obtenerVentasPorComprador("cliente");
        verify(service).obtenerTotalVentasEnRango(inicio, fin);
    }

    private UsernamePasswordAuthenticationToken authentication(String username, String role) {
        return new UsernamePasswordAuthenticationToken(
                username, "not-a-secret", List.of(new SimpleGrantedAuthority("ROLE_" + role)));
    }
}
