package com.inventory.util;

import com.inventory.model.User;
import com.inventory.service.PermissionService;
import com.inventory.service.UsuarioService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.lang.NonNull;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.util.AntPathMatcher;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;

import org.slf4j.Logger; // Importar la clase Logger
import org.slf4j.LoggerFactory; // Importar LoggerFactory

@Component
public class JwtFilter extends OncePerRequestFilter {

    @Autowired(required = false)
    private PermissionService permissionService;

    // Declaración del logger
    private static final Logger logger = LoggerFactory.getLogger(JwtFilter.class);

    @Autowired(required = false)
    private JwtUtil jwtUtil;

    @Autowired(required = false)
    private UsuarioService userService;

    private static final List<String> PUBLIC_PATHS = List.of(
            "/auth/login",
            "/auth/register-client",
            "/api/public/**");

    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    @Override
    protected boolean shouldNotFilter(@NonNull HttpServletRequest request) {
        String path = request.getRequestURI();
        return PUBLIC_PATHS.stream().anyMatch(pattern -> pathMatcher.match(pattern, path));
    }

    @Override
    protected void doFilterInternal(@SuppressWarnings("null") HttpServletRequest request,
            @SuppressWarnings("null") HttpServletResponse response, @SuppressWarnings("null") FilterChain chain)
            throws ServletException, IOException {
        final String authorizationHeader = request.getHeader("Authorization");

        String username = null;
        String jwt = null;

        // Log para ver si el filtro se está ejecutando y qué URI se está solicitando
        logger.debug("Processing request for URI: {}", request.getRequestURI());

        if (authorizationHeader != null && authorizationHeader.startsWith("Bearer ") && jwtUtil != null) {
            jwt = authorizationHeader.substring(7);
            try {
                username = jwtUtil.extractUsername(jwt);
                logger.debug("JWT found. Extracted username: {}", username);
            } catch (Exception e) {
                logger.warn("No se pudo validar el token de autenticación.");
                username = null;
            }
        } else {
            if (authorizationHeader == null || !authorizationHeader.startsWith("Bearer ")) {
                logger.debug("No Authorization header or not a Bearer token for URI: {}", request.getRequestURI());
            } else {
                logger.warn("Authorization header present but JwtUtil bean is missing; skipping token parsing for URI: {}", request.getRequestURI());
            }
        }

        // Solo procede si hay un username válido y el contexto de seguridad no está ya autenticado
        if (username != null && SecurityContextHolder.getContext().getAuthentication() == null) {
            try {
                if (userService == null) {
                    logger.warn("UsuarioService bean not available; cannot load user {}. Skipping authentication.", username);
                    chain.doFilter(request, response);
                    return;
                }

                // Obtener la entidad User desde el servicio (necesitamos el rol y flags)
                var optUser = userService.getUserById(username);
                if (optUser.isEmpty()) {
                    logger.warn("Usuario no encontrado en la BD: {}", username);
                    chain.doFilter(request, response);
                    return;
                }

                User userEntity = optUser.get();

                if (!userEntity.isEnabled() || !userEntity.isAccountNonLocked()) {
                    logger.warn("Token rechazado para una cuenta inactiva o bloqueada.");
                    chain.doFilter(request, response);
                    return;
                }

                // El JWT ya contiene la identidad. Validarlo con un UserDetails
                // mínimo evita que un fallo secundario al cargar permisos convierta
                // una sesión válida en 401 antes de evaluar @PreAuthorize.
                UserDetails tokenUser = org.springframework.security.core.userdetails.User
                    .withUsername(username)
                    .password("")
                    .authorities(java.util.List.of())
                    .build();

                if (!jwtUtil.validateToken(jwt, tokenUser)) {
                    logger.warn("JWT validation failed for user: {}", username);
                    chain.doFilter(request, response);
                    return;
                }

                // Validar que el usuario tiene un rol válido
                if (userEntity.getRole() == null || userEntity.getRole().getName() == null || userEntity.getRole().getName().isBlank()) {
                    logger.warn("El usuario {} no tiene un rol válido.", username);
                    chain.doFilter(request, response);
                    return;
                }

                String roleName = userEntity.getRole().getName().trim();

                java.util.Collection<? extends org.springframework.security.core.GrantedAuthority> authorities;
                try {
                    if (permissionService == null) {
                        logger.error("El servicio de permisos no está disponible.");
                        response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE, "No se pudieron verificar los permisos.");
                        return;
                    }
                    authorities = permissionService.getAuthoritiesForRole(roleName);
                } catch (RuntimeException permissionError) {
                    logger.error("No se pudieron cargar permisos para {}.", username, permissionError);
                    response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE, "No se pudieron verificar los permisos.");
                    return;
                }

                UsernamePasswordAuthenticationToken authenticationToken = new UsernamePasswordAuthenticationToken(
                        tokenUser,
                        null,
                        authorities);

                authenticationToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));

                SecurityContextHolder.getContext().setAuthentication(authenticationToken);

                logger.debug("Usuario {} autenticado. Rol: {}. Authorities: {}", username, roleName, authorities);

            } catch (Exception e) {
                logger.error("Error durante el proceso de autenticación para {}: {}",
                        request.getRequestURI(), e.getClass().getSimpleName(), e);
            }
        } else if (SecurityContextHolder.getContext().getAuthentication() != null) {
            logger.debug("User already authenticated in SecurityContext for URI: {}", request.getRequestURI());
        }

        // Continúa con el siguiente filtro en la cadena
        chain.doFilter(request, response);
    }
}