package com.inventory.controller;

import com.inventory.repository.PublicProductProjection;
import com.inventory.repository.ProductRepository;
import com.inventory.service.ProductImageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class PublicProductControllerTest {

    @Mock
    ProductRepository productRepository;

    @Mock
    ProductImageService productImageService;

    MockMvc mockMvc;
    PublicProductProjection activeProduct;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(
                new PublicProductController(productRepository, productImageService)).build();
        activeProduct = new PublicProductProjection() {
            public String getId() { return "P-1"; }
            public String getName() { return "Filtro"; }
            public String getDescription() { return "Repuesto"; }
            public Double getPrice() { return 25000d; }
            public String getCategoryId() { return "CAT-1"; }
            public String getCategoryName() { return "Repuestos"; }
            public Long getApplianceTypeId() { return 3L; }
            public String getApplianceTypeName() { return "Lavadora"; }
            public String getImagePath() { return null; }
        };
    }

    @Test
    void publicListReturnsOnlyCommercialFieldsAndAllowsSearch() throws Exception {
        when(productRepository.findPublicProducts(eq("filtro"), isNull(), isNull(), eq(PageRequest.of(0, 24,
                org.springframework.data.domain.Sort.by("name")))))
                .thenReturn(new PageImpl<>(List.of(activeProduct)));

        mockMvc.perform(get("/api/public/productos")
                        .param("search", "filtro")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].name").value("Filtro"))
                .andExpect(jsonPath("$.content[0].price").value(25000))
                .andExpect(jsonPath("$.content[0].categoryName").value("Repuestos"))
                .andExpect(jsonPath("$.content[0].applianceTypeName").value("Lavadora"))
                .andExpect(jsonPath("$.content[0].quantity").doesNotExist())
                .andExpect(jsonPath("$.content[0].costo").doesNotExist());
        verify(productRepository).findPublicProducts(eq("filtro"), isNull(), isNull(), eq(PageRequest.of(0, 24,
                org.springframework.data.domain.Sort.by("name"))));
    }

    @Test
    void publicListFiltersByApplianceTypeAndSortsByPrice() throws Exception {
        var pageable = PageRequest.of(0, 24, org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "price"));
        when(productRepository.findPublicProducts(eq(""), isNull(), eq(3L), eq(pageable)))
                .thenReturn(new PageImpl<>(List.of(activeProduct)));

        mockMvc.perform(get("/api/public/productos")
                        .param("applianceTypeId", "3")
                        .param("sortBy", "price")
                        .param("direction", "desc")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].applianceTypeId").value(3));
        verify(productRepository).findPublicProducts(eq(""), isNull(), eq(3L), eq(pageable));
    }

    @Test
    void inactiveProductIsNotFound() throws Exception {
        when(productRepository.findPublicProductById("P-1")).thenReturn(java.util.Optional.empty());

        mockMvc.perform(get("/api/public/productos/P-1"))
                .andExpect(status().isNotFound());
    }

    @Test
    void rejectsOversizedPageRequests() throws Exception {
        mockMvc.perform(get("/api/public/productos").param("size", "500"))
                .andExpect(status().isBadRequest());
    }
}
