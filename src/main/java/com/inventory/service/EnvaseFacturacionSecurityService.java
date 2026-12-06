package com.inventory.service;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

@Service
public class EnvaseFacturacionSecurityService {

    public void require(Authentication authentication, String permission) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new AccessDeniedException("No autenticado.");
        }
        boolean allowed = authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals(permission));
        if (!allowed) {
            throw new AccessDeniedException("No tienes permiso para administrar envases facturadores.");
        }
    }
}
