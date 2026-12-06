package com.inventory.controller;

import com.inventory.dto.CreateUserRequest;
import com.inventory.dto.UpdatePswUserDto;
import com.inventory.model.Rol;
import com.inventory.model.User;
import com.inventory.repository.RolesRepository;
import com.inventory.service.SedeService;
import com.inventory.service.UsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UserManagementControllerTest {

    @Test
    void createUserUsesPasswordProvidedByAuthorizedAdministrator() {
        UserManagementController controller = new UserManagementController();
        UsuarioService userService = mock(UsuarioService.class);
        RolesRepository roleRepository = mock(RolesRepository.class);
        ReflectionTestUtils.setField(controller, "userService", userService);
        ReflectionTestUtils.setField(controller, "roleRepository", roleRepository);
        ReflectionTestUtils.setField(controller, "sedeService", mock(SedeService.class));

        Rol role = new Rol("TECNICO");
        when(roleRepository.findByName("TECNICO")).thenReturn(role);
        User createdUser = new User("tecnico-1", "encoded-password", role);
        when(userService.registerUser(any(UpdatePswUserDto.class))).thenReturn(createdUser);

        CreateUserRequest request = new CreateUserRequest();
        request.setUsername("tecnico-1");
        request.setPassword("strong-password");
        request.setRole("TECNICO");
        request.setEmail("tecnico@example.invalid");

        var response = controller.createUser(request);

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        verify(userService).registerUser(org.mockito.ArgumentMatchers.argThat(
                dto -> "strong-password".equals(dto.getNewPassword())));
        verify(userService).saveUser(eq(createdUser));
    }
}
