package com.inventory.controller;

import com.inventory.service.ClienteService;
import com.inventory.service.PermissionService;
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

@WebMvcTest(controllers = ClienteController.class)
public class ClienteFormDataTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ClienteService clienteService;

    @MockBean
    private PermissionService permissionService;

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
}
