package com.inventory.config;

import com.inventory.model.Rol;
import com.inventory.model.User;
import com.inventory.repository.RolesRepository;
import com.inventory.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminUserInitializerTest {

    @Test
    void noCreaUsuariosPredeterminadosSinSecretosDeInicializacion() {
        UserRepository users = mock(UserRepository.class);
        RolesRepository roles = mock(RolesRepository.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        when(roles.findByName("ADMIN")).thenReturn(new Rol("ADMIN"));
        when(roles.findByName("TECNICO")).thenReturn(new Rol("TECNICO"));
        when(roles.findByName("CLIENTE")).thenReturn(new Rol("CLIENTE"));
        when(encoder.encode(any(String.class))).thenReturn("encoded-password");

        AdminUserInitializer initializer = new AdminUserInitializer();
        ReflectionTestUtils.setField(initializer, "userRepository", users);
        ReflectionTestUtils.setField(initializer, "rolesRepository", roles);
        ReflectionTestUtils.setField(initializer, "passwordEncoder", encoder);
        ReflectionTestUtils.setField(initializer, "adminPassword", "");
        ReflectionTestUtils.setField(initializer, "technicianPassword", "");

        initializer.run();

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(users).save(userCaptor.capture());
        User attributionUser = userCaptor.getValue();
        assertEquals("ONLINE", attributionUser.getUsername());
        assertEquals("CLIENTE", attributionUser.getRole().getName());
        assertFalse(attributionUser.isActivo());
        assertNotNull(attributionUser.getPassword());
        verify(users, never()).save(org.mockito.ArgumentMatchers.argThat(
                user -> user != null && ("ADMIN".equals(user.getUsername()) || "TECNICO".equals(user.getUsername()))));
        verify(users).existsById("ADMIN");
    }
}
