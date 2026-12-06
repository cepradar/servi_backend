package com.inventory.controller;

import com.inventory.model.CategoriaElectrodomestico;
import com.inventory.model.Servicio;
import com.inventory.repository.ServicioRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class PublicServicioControllerTest {

    @Mock
    ServicioRepository servicioRepository;

    @Test
    void listsOnlyCommercialServiceFields() throws Exception {
        Servicio servicio = new Servicio();
        servicio.setCodigo("SRV-INTERNO");
        servicio.setNombre("Mantenimiento de lavadora");
        servicio.setDescripcion("Revisión completa");
        servicio.setPrecioBase(new BigDecimal("80000"));
        servicio.setCategoriaElectrodomestico(new CategoriaElectrodomestico("Lavadora"));
        when(servicioRepository.findByActivoTrueOrderByNombreAsc()).thenReturn(List.of(servicio));

        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new PublicServicioController(servicioRepository)).build();

        mockMvc.perform(get("/api/public/servicios").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Mantenimiento de lavadora"))
                .andExpect(jsonPath("$[0].applianceTypeName").value("Lavadora"))
                .andExpect(jsonPath("$[0].codigo").doesNotExist());
    }
}
