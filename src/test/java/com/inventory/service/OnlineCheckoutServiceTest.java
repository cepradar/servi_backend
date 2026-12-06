package com.inventory.service;

import com.inventory.dto.CheckoutItemRequest;
import com.inventory.dto.CheckoutRequest;
import com.inventory.exception.CheckoutPriceChangedException;
import com.inventory.model.Cliente;
import com.inventory.model.DocumentoTipo;
import com.inventory.model.Product;
import com.inventory.model.Sede;
import com.inventory.model.User;
import com.inventory.model.Venta;
import com.inventory.model.VentaDetalle;
import com.inventory.repository.ClienteRepository;
import com.inventory.repository.OrdenDeServicioRepository;
import com.inventory.repository.ProductRepository;
import com.inventory.repository.SedeRepository;
import com.inventory.repository.UserRepository;
import com.inventory.repository.UsuarioSedeRepository;
import com.inventory.repository.VentaDetalleRepository;
import com.inventory.repository.VentaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OnlineCheckoutServiceTest {

    private static final String CHECKOUT_KEY = "890d2fb2-4979-41e2-a97a-47e3af28d605";

    @Mock VentaRepository ventaRepository;
    @Mock ProductRepository productRepository;
    @Mock UserRepository userRepository;
    @Mock ClienteRepository clienteRepository;
    @Mock AuditoriaService auditoriaService;
    @Mock VentaDetalleRepository ventaDetalleRepository;
    @Mock OrdenDeServicioRepository ordenDeServicioRepository;
    @Mock SedeRepository sedeRepository;
    @Mock UsuarioSedeRepository usuarioSedeRepository;

    private VentasService service;
    private Product product;
    private Cliente client;
    private Sede onlineBranch;
    private User buyer;

    @BeforeEach
    void setUp() {
        service = new VentasService();
        ReflectionTestUtils.setField(service, "ventaRepository", ventaRepository);
        ReflectionTestUtils.setField(service, "productRepository", productRepository);
        ReflectionTestUtils.setField(service, "userRepository", userRepository);
        ReflectionTestUtils.setField(service, "clienteRepository", clienteRepository);
        ReflectionTestUtils.setField(service, "auditoriaService", auditoriaService);
        ReflectionTestUtils.setField(service, "ventaDetalleRepository", ventaDetalleRepository);
        ReflectionTestUtils.setField(service, "ordenDeServicioRepository", ordenDeServicioRepository);
        ReflectionTestUtils.setField(service, "sedeRepository", sedeRepository);
        ReflectionTestUtils.setField(service, "usuarioSedeRepository", usuarioSedeRepository);
        ReflectionTestUtils.setField(service, "onlineBranchCode", "ONLINE");

        product = new Product();
        product.setId("P-1");
        product.setName("Filtro");
        product.setPrice(25000);
        product.setQuantity(5);

        client = new Cliente();
        client.setId(42L);
        client.setNit("123456789-0");
        client.setTipoDocumento(new DocumentoTipo("NIT", "NIT", true));
        client.setEmail("buyer@example.test");
        client.setNombre("Ana");
        client.setApellido("Cliente");
        client.setActivo(true);

        onlineBranch = new Sede("ONLINE", "ONLINE");
        buyer = new User();
        buyer.setUsername("buyer@example.test");
        buyer.setEmail("buyer@example.test");
        buyer.setCedula("123456789");
        buyer.setActivo(true);

    }

    @Test
    void checkoutUsesDatabasePriceAndCreatesPendingSaleWithoutDecrementingStock() {
        prepareCheckout();
        when(sedeRepository.save(any(Sede.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(ventaRepository.save(any(Venta.class))).thenAnswer(invocation -> invocation.getArgument(0));
        var response = service.registrarCheckout(request("25000.00"), "buyer@example.test");

        assertEquals("ONLINE-V-000001", response.getReference());
        assertEquals("ABIERTA", response.getStatus());
        assertEquals(new BigDecimal("50000.00"), response.getTotal());
        assertEquals(5, product.getQuantity());
        assertEquals("Filtro", response.getItems().get(0).getProductName());
        ArgumentCaptor<Venta> saleCaptor = ArgumentCaptor.forClass(Venta.class);
        verify(ventaRepository).save(saleCaptor.capture());
        assertEquals(CHECKOUT_KEY, saleCaptor.getValue().getCheckoutKey());
        assertEquals(buyer, saleCaptor.getValue().getUsuario());
        assertEquals(client, saleCaptor.getValue().getCliente());
    }

    @Test
    void checkoutMatchesFullNitWithoutSeparatorToClientDocumentWithoutVerifier() {
        buyer.setCedula("1234567890");
        client.setNit("123456789");
        prepareCheckout();
        when(sedeRepository.save(any(Sede.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(ventaRepository.save(any(Venta.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.registrarCheckout(request("25000.00"), "buyer@example.test");

        ArgumentCaptor<Venta> saleCaptor = ArgumentCaptor.forClass(Venta.class);
        verify(ventaRepository).save(saleCaptor.capture());
        assertEquals(client, saleCaptor.getValue().getCliente());
    }

    @Test
    void checkoutRejectsStalePricesBeforePersisting() {
        prepareCheckout();
        assertThrows(CheckoutPriceChangedException.class,
                () -> service.registrarCheckout(request("20000.00"), "buyer@example.test"));
        verify(ventaRepository, never()).save(any(Venta.class));
        assertEquals(5, product.getQuantity());
    }

    @Test
    void checkoutReplayWithSameKeyAndPayloadReturnsTheExistingSale() {
        Venta existing = onlineSale();
        when(sedeRepository.findByCodigoSedeParaActualizacion("ONLINE")).thenReturn(Optional.of(onlineBranch));
        when(userRepository.findById("buyer@example.test")).thenReturn(Optional.of(buyer));
        prepareBuyerProfile();
        when(ventaRepository.findByCheckoutKey(CHECKOUT_KEY)).thenReturn(Optional.of(existing));

        var response = service.registrarCheckout(request("25000.00"), "buyer@example.test");

        assertEquals("ONLINE-V-000001", response.getReference());
        assertEquals(new BigDecimal("50000.00"), response.getTotal());
        verify(ventaRepository, never()).save(any(Venta.class));
    }

    @Test
    void checkoutReplayRejectsDifferentPayloadForSameKey() {
        Venta existing = onlineSale();
        when(sedeRepository.findByCodigoSedeParaActualizacion("ONLINE")).thenReturn(Optional.of(onlineBranch));
        when(userRepository.findById("buyer@example.test")).thenReturn(Optional.of(buyer));
        prepareBuyerProfile();
        when(ventaRepository.findByCheckoutKey(CHECKOUT_KEY)).thenReturn(Optional.of(existing));

        assertThrows(IllegalStateException.class,
                () -> service.registrarCheckout(request("25001.00"), "buyer@example.test"));
        verify(ventaRepository, never()).save(any(Venta.class));
    }

    @Test
    void checkoutReplayRejectsAnotherAccountLinkedToTheSameClient() {
        Venta existing = onlineSale();
        User otherBuyer = new User();
        otherBuyer.setUsername("other@example.test");
        otherBuyer.setCedula(buyer.getCedula());
        otherBuyer.setActivo(true);
        when(sedeRepository.findByCodigoSedeParaActualizacion("ONLINE")).thenReturn(Optional.of(onlineBranch));
        when(userRepository.findById("other@example.test")).thenReturn(Optional.of(otherBuyer));
        prepareBuyerProfile();
        when(ventaRepository.findByCheckoutKey(CHECKOUT_KEY)).thenReturn(Optional.of(existing));

        assertThrows(IllegalStateException.class,
                () -> service.registrarCheckout(request("25000.00"), "other@example.test"));
        verify(ventaRepository, never()).save(any(Venta.class));
    }

    @Test
    void purchaseHistoryQueriesOnlyTheAuthenticatedClientsCheckoutSales() {
        Venta sale = onlineSale();
        when(userRepository.findById("buyer@example.test")).thenReturn(Optional.of(buyer));
        prepareBuyerProfile();
        when(ventaRepository.findByCliente_IdAndUsuario_UsernameAndCheckoutKeyIsNotNullOrderByFechaDesc(
            42L, "buyer@example.test"))
                .thenReturn(List.of(sale));

        var purchases = service.obtenerComprasCliente("buyer@example.test");

        assertEquals(1, purchases.size());
        assertEquals("ONLINE-V-000001", purchases.get(0).getReference());
        verify(ventaRepository).findByCliente_IdAndUsuario_UsernameAndCheckoutKeyIsNotNullOrderByFechaDesc(
            42L, "buyer@example.test");
        verify(ventaRepository, never()).findAll();
    }

    @Test
    void paymentDeductsStockAtomicallyOnlyWhenOnlineSaleIsPaid() {
        Venta sale = onlineSale();
        when(ventaRepository.findByIdForUpdate("ONLINE-V-000001")).thenReturn(Optional.of(sale));
        when(ventaRepository.save(any(Venta.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(productRepository.findByIdForUpdate("P-1")).thenReturn(Optional.of(product));

        boolean paid = service.confirmarPagoCheckoutAprobado("ONLINE-V-000001");

        assertTrue(paid);
        assertEquals("PAGADA", sale.getEstado());
        assertEquals(3, product.getQuantity());
        verify(auditoriaService).registrarMovimiento(
                "P-1", 5, 3, new BigDecimal("25000.00"), new BigDecimal("25000.00"),
                "VC", "Venta online ONLINE-V-000001", "ONLINE", "ONLINE-V-000001");
    }

    @Test
    void paymentKeepsSaleOpenWhenLockedStockIsInsufficient() {
        Venta sale = onlineSale();
        product.setQuantity(1);
        when(ventaRepository.findByIdForUpdate("ONLINE-V-000001")).thenReturn(Optional.of(sale));
        when(productRepository.findByIdForUpdate("P-1")).thenReturn(Optional.of(product));

        assertThrows(IllegalStateException.class, () -> service.confirmarPagoCheckoutAprobado("ONLINE-V-000001"));

        assertEquals("ABIERTA", sale.getEstado());
        assertEquals(1, product.getQuantity());
        verify(auditoriaService, never()).registrarMovimiento(
                any(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void manualPaymentRejectsOnlineSaleWithoutChangingStockOrStatus() {
        Venta sale = onlineSale();
        when(ventaRepository.findByIdForUpdate("ONLINE-V-000001")).thenReturn(Optional.of(sale));
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "admin", null, List.of(new SimpleGrantedAuthority("ROLE_ADMIN"), new SimpleGrantedAuthority("sales.create"))));

        assertThrows(IllegalStateException.class, () -> service.pagarVenta("ONLINE-V-000001", "EFECTIVO"));

        assertEquals("ABIERTA", sale.getEstado());
        assertEquals(5, product.getQuantity());
        verify(ventaRepository, never()).save(any(Venta.class));
        verify(productRepository, never()).findByIdForUpdate(anyString());
    }

    @AfterEach
    void clearAuthentication() {
        SecurityContextHolder.clearContext();
    }

    private CheckoutRequest request(String expectedPrice) {
        CheckoutItemRequest item = new CheckoutItemRequest();
        item.setProductId("P-1");
        item.setQuantity(2);
        item.setExpectedUnitPrice(new BigDecimal(expectedPrice));
        CheckoutRequest request = new CheckoutRequest();
        request.setIdempotencyKey(CHECKOUT_KEY);
        request.setItems(List.of(item));
        return request;
    }

    private void prepareCheckout() {
        when(sedeRepository.findByCodigoSedeParaActualizacion("ONLINE")).thenReturn(Optional.of(onlineBranch));
        when(userRepository.findById("buyer@example.test")).thenReturn(Optional.of(buyer));
        prepareBuyerProfile();
        when(ventaRepository.findByCheckoutKey(CHECKOUT_KEY)).thenReturn(Optional.empty());
        when(productRepository.findById("P-1")).thenReturn(Optional.of(product));
    }

    private void prepareBuyerProfile() {
        when(clienteRepository.findByNit(buyer.getCedula())).thenReturn(List.of());
        when(clienteRepository.findAllNitClients()).thenReturn(List.of(client));
    }

    private Venta onlineSale() {
        Venta sale = new Venta();
        sale.setId("ONLINE-V-000001");
        sale.setCliente(client);
        sale.setUsuario(buyer);
        sale.setSede(onlineBranch);
        sale.setFecha(java.time.LocalDateTime.now());
        sale.setEstado("ABIERTA");
        sale.setCheckoutKey(CHECKOUT_KEY);
        VentaDetalle detail = new VentaDetalle(sale, product, 2, new BigDecimal("25000.00"));
        sale.setDetalles(new ArrayList<>(List.of(detail)));
        return sale;
    }
}
