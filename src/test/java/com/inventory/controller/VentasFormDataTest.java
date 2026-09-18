package com.inventory.controller;

import com.inventory.service.VentasService;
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
public class VentasFormDataTest {

    private MockMvc mockMvc;

    @Mock
    private VentasService ventasService;

    @BeforeEach
    public void setup() {
        VentasController controller = new VentasController();
        ReflectionTestUtils.setField(controller, "ventasService", ventasService);
        this.mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setMessageConverters(new MappingJackson2HttpMessageConverter())
                .build();
    }

    @Test
    public void ventasFormDataReturnsKeys() throws Exception {
        when(ventasService.listarFormData()).thenReturn(Map.of("clientes", java.util.List.of(), "productos", java.util.List.of(), "sedes", java.util.List.of(), "formasPago", java.util.List.of()));

        mockMvc.perform(get("/api/ventas/form-data")
                .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clientes").exists())
                .andExpect(jsonPath("$.productos").exists());
    }
}
