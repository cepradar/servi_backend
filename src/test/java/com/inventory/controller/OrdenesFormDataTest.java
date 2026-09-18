package com.inventory.controller;

import com.inventory.service.OrdenDeServicioService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;

import java.util.Map;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
public class OrdenesFormDataTest {

    private MockMvc mockMvc;

    @Mock
    private OrdenDeServicioService ordenService;

    @BeforeEach
    public void setup() {
        OrdenDeServicioController controller = new OrdenDeServicioController();
        ReflectionTestUtils.setField(controller, "service", ordenService);
        this.mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setMessageConverters(new MappingJackson2HttpMessageConverter())
                .build();
    }

    @Test
    public void ordenesFormDataReturnsKeys() throws Exception {
        when(ordenService.listarFormData()).thenReturn(Map.of("clientes", java.util.List.of(), "servicios", java.util.List.of(), "tecnicos", java.util.List.of(), "sedes", java.util.List.of(), "estados", java.util.List.of()));

        mockMvc.perform(get("/api/servicios-reparacion/form-data")
                .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.servicios").exists())
                .andExpect(jsonPath("$.tecnicos").exists());
    }
}
