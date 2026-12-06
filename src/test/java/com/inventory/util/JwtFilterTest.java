package com.inventory.util;

import com.inventory.model.User;
import com.inventory.model.Rol;
import com.inventory.service.PermissionService;
import com.inventory.service.UsuarioService;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import java.util.Optional;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class JwtFilterTest {

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void rejectsJwtWhenAccountIsInactive() throws ServletException, IOException {
        User user = new User();
        user.setUsername("user-1");
        user.setActivo(false);

        assertAccountCannotAuthenticate(user);
    }

    @Test
    void rejectsJwtWhenAccountIsLocked() throws ServletException, IOException {
        User user = new User();
        user.setUsername("user-1");
        user.setCuentaBloqueada(true);

        assertAccountCannotAuthenticate(user);
    }

    @Test
    void rejectsAuthenticationWhenPermissionsCannotBeLoaded() throws ServletException, IOException {
        UsuarioService userService = mock(UsuarioService.class);
        JwtUtil jwtUtil = mock(JwtUtil.class);
        PermissionService permissions = mock(PermissionService.class);
        User user = new User();
        user.setUsername("user-1");
        user.setRole(new Rol("ADMIN"));
        when(jwtUtil.extractUsername("signed-token")).thenReturn("user-1");
        when(jwtUtil.validateToken(anyString(), any())).thenReturn(true);
        when(userService.getUserById("user-1")).thenReturn(Optional.of(user));
        when(permissions.getAuthoritiesForRole("ADMIN")).thenThrow(new IllegalStateException("permissions unavailable"));

        JwtFilter filter = new JwtFilter();
        ReflectionTestUtils.setField(filter, "userService", userService);
        ReflectionTestUtils.setField(filter, "jwtUtil", jwtUtil);
        ReflectionTestUtils.setField(filter, "permissionService", permissions);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer signed-token");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        assertEquals(503, response.getStatus());
        assertNull(chain.getRequest());
    }

    @Test
    void readsCurrentPermissionsWhenTheSameTokenIsReused() throws ServletException, IOException {
        UsuarioService userService = mock(UsuarioService.class);
        JwtUtil jwtUtil = mock(JwtUtil.class);
        PermissionService permissions = mock(PermissionService.class);
        User user = new User();
        user.setUsername("user-1");
        user.setRole(new Rol("TECNICO"));
        when(jwtUtil.extractUsername("signed-token")).thenReturn("user-1");
        when(jwtUtil.validateToken(anyString(), any())).thenReturn(true);
        when(userService.getUserById("user-1")).thenReturn(Optional.of(user));
        doReturn(List.of(new SimpleGrantedAuthority("ROLE_TECNICO"), new SimpleGrantedAuthority("sales.create")))
                .doReturn(List.of(new SimpleGrantedAuthority("ROLE_TECNICO")))
                .when(permissions).getAuthoritiesForRole("TECNICO");

        JwtFilter filter = new JwtFilter();
        ReflectionTestUtils.setField(filter, "userService", userService);
        ReflectionTestUtils.setField(filter, "jwtUtil", jwtUtil);
        ReflectionTestUtils.setField(filter, "permissionService", permissions);
        MockHttpServletRequest first = new MockHttpServletRequest();
        first.addHeader("Authorization", "Bearer signed-token");
        filter.doFilter(first, new MockHttpServletResponse(), new MockFilterChain());
        assertTrue(SecurityContextHolder.getContext().getAuthentication().getAuthorities()
                .contains(new SimpleGrantedAuthority("sales.create")));

        SecurityContextHolder.clearContext();
        MockHttpServletRequest second = new MockHttpServletRequest();
        second.addHeader("Authorization", "Bearer signed-token");
        filter.doFilter(second, new MockHttpServletResponse(), new MockFilterChain());
        assertFalse(SecurityContextHolder.getContext().getAuthentication().getAuthorities()
                .contains(new SimpleGrantedAuthority("sales.create")));
    }

    private void assertAccountCannotAuthenticate(User user) throws ServletException, IOException {
        UsuarioService userService = mock(UsuarioService.class);
        JwtUtil jwtUtil = mock(JwtUtil.class);
        PermissionService permissionService = mock(PermissionService.class);
        when(jwtUtil.extractUsername("signed-token")).thenReturn("user-1");
        when(userService.getUserById("user-1")).thenReturn(Optional.of(user));

        JwtFilter filter = new JwtFilter();
        ReflectionTestUtils.setField(filter, "userService", userService);
        ReflectionTestUtils.setField(filter, "jwtUtil", jwtUtil);
        ReflectionTestUtils.setField(filter, "permissionService", permissionService);

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer signed-token");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(userService).getUserById("user-1");
    }
}
