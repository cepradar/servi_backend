package com.inventory.controller;

import com.inventory.repository.RolesRepository;
import com.inventory.service.SedeService;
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

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

@ExtendWith(MockitoExtension.class)
public class UsersFormDataTest {

    private MockMvc mockMvc;

    @Mock
    private RolesRepository rolesRepository;

    @Mock
    private SedeService sedeService;

    @BeforeEach
    public void setup() {
        UserManagementController controller = new UserManagementController();
        ReflectionTestUtils.setField(controller, "roleRepository", rolesRepository);
        ReflectionTestUtils.setField(controller, "sedeService", sedeService);
        this.mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setMessageConverters(new MappingJackson2HttpMessageConverter())
                .build();
    }

    @Test
    public void usersFormDataReturnsKeys() throws Exception {
        when(rolesRepository.findAll()).thenReturn(List.of());
        when(sedeService.listarSedesActivas()).thenReturn(List.of());

        mockMvc.perform(get("/api/users/form-data")
                .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.roles").exists())
                .andExpect(jsonPath("$.sedes").exists());
    }
}
