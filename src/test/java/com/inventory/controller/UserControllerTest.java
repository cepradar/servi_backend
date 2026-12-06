package com.inventory.controller;

import com.inventory.dto.LoginRequest;
import com.inventory.dto.RegisterRequest;
import com.inventory.dto.UpdatePswUserDto;
import com.inventory.dto.UserDto;
import com.inventory.model.Rol;
import com.inventory.model.User;
import com.inventory.service.PermissionService;
import com.inventory.service.UsuarioService;
import com.inventory.util.JwtUtil;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.core.Authentication;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class UserControllerTest {

    @Test
    void registerUserDevuelveUnDtoSinContrasena() throws Exception {
        UserController controller = new UserController();
        UsuarioService usuarioService = mock(UsuarioService.class);
        ReflectionTestUtils.setField(controller, "userService", usuarioService);

        Rol role = new Rol("TECNICO");
        User createdUser = new User("tecnico-nuevo", "bcrypt-hash", role);
        when(usuarioService.registerUser(any(UpdatePswUserDto.class))).thenReturn(createdUser);

        RegisterRequest request = new RegisterRequest();
        request.setUsername("tecnico-nuevo");
        request.setPassword("plain-password");
        request.setRole(role);

        ResponseEntity<?> response = controller.registerUser(request);

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertInstanceOf(UserDto.class, response.getBody());
        String json = new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(response.getBody());
        assertFalse(json.contains("password"));
        assertFalse(json.contains("bcrypt-hash"));
    }

    @Test
    void loginIncluyeDatosDePerfilEnLaRespuesta() throws Exception {
        UserController controller = new UserController();
        UsuarioService usuarioService = mock(UsuarioService.class);
        AuthenticationManager authenticationManager = mock(AuthenticationManager.class);
        JwtUtil jwtUtil = mock(JwtUtil.class);
        PermissionService permissionService = mock(PermissionService.class);

        ReflectionTestUtils.setField(controller, "userService", usuarioService);
        ReflectionTestUtils.setField(controller, "authenticationManager", authenticationManager);
        ReflectionTestUtils.setField(controller, "jwtUtil", jwtUtil);
        ReflectionTestUtils.setField(controller, "permissionService", permissionService);

        User user = new User();
        user.setUsername("TECNICO");
        user.setFirstName("Carlos");
        user.setLastName("Prada");
        user.setEmail("tecnico@local");
        user.setRole(new Rol("TECNICO"));

        when(authenticationManager.authenticate(any())).thenReturn(null);
        when(usuarioService.findByUsername("TECNICO")).thenReturn(Optional.of(new UserDto(user)));
        when(permissionService.getActivePermissionCodes("TECNICO"))
                .thenReturn(java.util.List.of("orders.read"));
        when(jwtUtil.generateToken("TECNICO", "TECNICO", java.util.List.of("orders.read")))
                .thenReturn("jwt-token");

        LoginRequest request = new LoginRequest();
        request.setUsername("TECNICO");
        request.setPassword("TECNICO");

        Map<String, String> response = controller.login(request);

        assertEquals("jwt-token", response.get("token"));
        assertEquals("Carlos", response.get("firstName"));
        assertEquals("Prada", response.get("lastName"));
        assertEquals("Carlos Prada", response.get("fullName"));
        assertEquals("Carlos Prada", response.get("displayName"));
        assertEquals("Carlos Prada", response.get("name"));
    }

    @Test
    void getCurrentUserProfileDevuelveElPerfilAutenticado() {
        UserController controller = new UserController();
        UsuarioService usuarioService = mock(UsuarioService.class);

        ReflectionTestUtils.setField(controller, "userService", usuarioService);

        User user = new User();
        user.setUsername("ADMIN");
        user.setFirstName("Admin");
        user.setLastName("Inicial");
        user.setRole(new Rol("ADMIN"));

        when(usuarioService.findByUsername("ADMIN")).thenReturn(Optional.of(new UserDto(user)));

        Authentication authentication = mock(Authentication.class);
        when(authentication.getName()).thenReturn("ADMIN");

        ResponseEntity<?> response = controller.getCurrentUserProfile(authentication);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertInstanceOf(Map.class, response.getBody());
        Map<?, ?> body = (Map<?, ?>) response.getBody();
        assertEquals("Admin Inicial", body.get("displayName"));
        assertTrue(body.containsKey("fullName"));
    }

    @Test
    void changePasswordResuelveUsuarioDesdeAuthorizationHeader() {
        UserController controller = new UserController();
        UsuarioService usuarioService = mock(UsuarioService.class);
        JwtUtil jwtUtil = mock(JwtUtil.class);
        HttpServletRequest request = mock(HttpServletRequest.class);

        ReflectionTestUtils.setField(controller, "userService", usuarioService);
        ReflectionTestUtils.setField(controller, "jwtUtil", jwtUtil);

        when(request.getHeader("Authorization")).thenReturn("Bearer jwt-token");
        when(jwtUtil.extractUsername("jwt-token")).thenReturn("TECNICO");
        when(usuarioService.updatePassword("TECNICO", "Anterior123", "NuevaClave123")).thenReturn(true);

        ResponseEntity<Map<String, String>> response = controller.changePassword(
                Map.of("currentPassword", "Anterior123", "newPassword", "NuevaClave123"),
                null,
                request
        );

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals("Contraseña actualizada correctamente", response.getBody().get("message"));
    }
}
