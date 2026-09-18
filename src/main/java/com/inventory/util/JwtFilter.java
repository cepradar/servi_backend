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
            "/auth/register",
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
                logger.error("Error al extraer el username del token: {}", e.getMessage());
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

                // Cargar UserDetails (construido por loadUserByUsername)
                UserDetails userDetails = userService.loadUserByUsername(username);

                if (!jwtUtil.validateToken(jwt, userDetails)) {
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

                // Preferimos permisos presentes en el token (si los incluye); si no, consultamos la BD
                java.util.List<String> tokenPerms = jwtUtil.extractPermissions(jwt);
                java.util.Collection authorities;
                if (tokenPerms != null && !tokenPerms.isEmpty()) {
                    java.util.Set<String> authNames = new java.util.LinkedHashSet<>();
                    authNames.add("ROLE_" + roleName);
                    tokenPerms.stream().filter(p -> p != null && !p.isBlank()).forEach(authNames::add);
                    authorities = authNames.stream().map(org.springframework.security.core.authority.SimpleGrantedAuthority::new).collect(java.util.stream.Collectors.toList());
                } else {
                    authorities = permissionService != null ? permissionService.getAuthoritiesForRole(roleName) : java.util.List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_" + roleName));
                }

                UsernamePasswordAuthenticationToken authenticationToken = new UsernamePasswordAuthenticationToken(
                        userDetails,
                        null,
                        authorities);

                authenticationToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));

                SecurityContextHolder.getContext().setAuthentication(authenticationToken);

                logger.debug("Usuario {} autenticado. Rol: {}. Authorities: {}", username, roleName, authorities);

            } catch (Exception e) {
                logger.error("Error during authentication process for user {}: {}", username, e.getMessage());
            }
        } else if (SecurityContextHolder.getContext().getAuthentication() != null) {
            logger.debug("User already authenticated in SecurityContext for URI: {}", request.getRequestURI());
        }

        // Continúa con el siguiente filtro en la cadena
        chain.doFilter(request, response);
    }
}