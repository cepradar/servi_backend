package com.inventory.controller;

import com.inventory.service.ClienteService;
import com.inventory.service.ProductoService;
import com.inventory.service.VentasService;
import com.inventory.service.OrdenDeServicioService;
import com.inventory.service.SedeService;
import com.inventory.repository.RolesRepository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = { ClienteController.class, ProductController.class, UserManagementController.class, VentasController.class, OrdenDeServicioController.class })
public class FormDataEndpointsTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ClienteService clienteService;

    @MockBean
    private ProductoService productoService;

    @MockBean
    private VentasService ventasService;

    @MockBean
    private OrdenDeServicioService ordenService;

    @MockBean
    private RolesRepository rolesRepository;

    @MockBean
    private SedeService sedeService;

    @Test
    public void clientesFormDataRequiresClientsReadAndReturnsKeys() throws Exception {
        when(clienteService.listarFormData()).thenReturn(Map.of(
                "documentoTipos", java.util.List.of(Map.of("id","CC","name","Cédula")),
                "categoryClients", java.util.List.of(Map.of("id","PART","name","PARTICULARES")),
                "ciudades", java.util.List.of(Map.of("ciudadCod","05001","nombre","Medellín"))
        ));

        mockMvc.perform(get("/api/clientes/form-data")
                .with(user("u").authorities(new SimpleGrantedAuthority("clients.read")))
                .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.documentoTipos").exists())
                .andExpect(jsonPath("$.categoryClients").exists())
                .andExpect(jsonPath("$.ciudades").exists());
    }

    @Test
    public void productsFormDataRequiresProductsReadAndReturnsKeys() throws Exception {
        when(productoService.listarFormData()).thenReturn(Map.of("marcas", java.util.List.of(), "categorias", java.util.List.of(), "proveedores", java.util.List.of(), "unidades", java.util.List.of()));

        mockMvc.perform(get("/api/products/form-data")
                .with(user("u").authorities(new SimpleGrantedAuthority("products.read")))
                .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.marcas").exists())
                .andExpect(jsonPath("$.categorias").exists());
    }

    @Test
    public void usersFormDataRequiresUsersReadAndReturnsKeys() throws Exception {
        when(rolesRepository.findAll()).thenReturn(java.util.List.of());
        when(sedeService.listarSedesActivas()).thenReturn(java.util.List.of());

        mockMvc.perform(get("/api/users/form-data")
                .with(user("u").authorities(new SimpleGrantedAuthority("users.read")))
                .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles").exists())
                .andExpect(jsonPath("$.sedes").exists());
    }

    @Test
    public void ventasFormDataRequiresSalesReadAndReturnsKeys() throws Exception {
        when(ventasService.listarFormData()).thenReturn(Map.of("clientes", java.util.List.of(), "productos", java.util.List.of(), "sedes", java.util.List.of(), "formasPago", java.util.List.of()));

        mockMvc.perform(get("/api/ventas/form-data")
                .with(user("u").authorities(new SimpleGrantedAuthority("sales.read")))
                .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clientes").exists())
                .andExpect(jsonPath("$.productos").exists());
    }

    @Test
    public void ordenesFormDataRequiresOrdersReadAndReturnsKeys() throws Exception {
        when(ordenService.listarFormData()).thenReturn(Map.of("clientes", java.util.List.of(), "servicios", java.util.List.of(), "tecnicos", java.util.List.of(), "sedes", java.util.List.of(), "estados", java.util.List.of()));

        mockMvc.perform(get("/api/ordenes/form-data")
                .with(user("u").authorities(new SimpleGrantedAuthority("orders.read")))
                .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.servicios").exists())
                .andExpect(jsonPath("$.tecnicos").exists());
    }
}
