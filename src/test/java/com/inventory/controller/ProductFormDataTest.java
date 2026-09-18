package com.inventory.controller;

import com.inventory.service.ProductoService;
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
public class ProductFormDataTest {

        private MockMvc mockMvc;

        @Mock
        private ProductoService productoService;

        @BeforeEach
        public void setup() {
            ProductController controller = new ProductController();
            ReflectionTestUtils.setField(controller, "productService", productoService);
            this.mockMvc = MockMvcBuilders.standaloneSetup(controller)
                    .setMessageConverters(new MappingJackson2HttpMessageConverter())
                    .build();
        }

        @Test
        public void productsFormDataReturnsKeys() throws Exception {
            when(productoService.listarFormData()).thenReturn(Map.of("marcas", java.util.List.of(), "categorias", java.util.List.of(), "proveedores", java.util.List.of(), "unidades", java.util.List.of()));

            mockMvc.perform(get("/api/products/form-data")
                    .accept(MediaType.APPLICATION_JSON))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.marcas").exists())
                    .andExpect(jsonPath("$.categorias").exists());
        }
    }
