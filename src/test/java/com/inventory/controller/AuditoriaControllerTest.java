package com.inventory.controller;

import com.inventory.dto.AuditoriaDto;
import com.inventory.service.AuditoriaService;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuditoriaControllerTest {

    @Test
    void registrarMovimientoUsaElUsuarioAutenticadoYNoElEnviadoPorElCliente() {
        AuditoriaController controller = new AuditoriaController();
        AuditoriaService service = mock(AuditoriaService.class);
        Authentication authentication = mock(Authentication.class);
        ReflectionTestUtils.setField(controller, "auditoriaService", service);
        when(authentication.getName()).thenReturn("usuario-autenticado");
        when(service.registrarMovimiento(
                eq("product-1"), any(), any(), any(), any(), eq("AJUSTE"), eq("cambio"),
                eq("usuario-autenticado"), eq(null)))
                .thenReturn(new AuditoriaDto());

        ResponseEntity<AuditoriaDto> response = controller.registrarMovimiento(
                "product-1", null, null, null, null, null, "AJUSTE", "cambio",
                "usuario-atacante", authentication, null);

        assertEquals(200, response.getStatusCode().value());
        verify(service).registrarMovimiento(
                eq("product-1"), any(), any(), any(), any(), eq("AJUSTE"), eq("cambio"),
                eq("usuario-autenticado"), eq(null));
    }
}
