package com.inventory.service;

import com.inventory.repository.FacturaRepository;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

@Service
public class FacturaAccesoService {

    private final FacturaRepository facturas;

    public FacturaAccesoService(FacturaRepository facturas) {
        this.facturas = facturas;
    }

    public boolean puedeAcceder(Authentication authentication, Long facturaId) {
        if (authentication == null || !authentication.isAuthenticated()) return false;
        if (authentication.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"))) return true;
        return authentication.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_TECNICO"))
                && facturas.perteneceATecnico(facturaId, authentication.getName());
    }
}