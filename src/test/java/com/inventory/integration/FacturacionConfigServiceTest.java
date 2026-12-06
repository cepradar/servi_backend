package com.inventory.integration;

import com.inventory.dto.FacturacionConfigDto;
import com.inventory.dto.FacturacionConfigRequest;
import com.inventory.service.FacturacionConfigService;
import com.inventory.service.FacturacionDeshabilitadaException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("local")
@Transactional
class FacturacionConfigServiceTest {

    @Autowired FacturacionConfigService service;

    @Test
    void prefijoYConsecutivoDefinenLaProximaFactura() {
        FacturacionConfigDto dto = service.actualizar(new FacturacionConfigRequest(true, " fac ", 125L), "test");

        assertEquals("FAC", dto.prefijo());
        assertEquals(125, dto.ultimoConsecutivo());
        assertEquals("FAC-000126", dto.proximaFactura());
    }

    @Test
    void rechazaPrefijosYConsecutivosInvalidos() {
        assertThrows(IllegalArgumentException.class,
                () -> service.actualizar(new FacturacionConfigRequest(true, "  ", 1L), "test"));
        assertThrows(IllegalArgumentException.class,
                () -> service.actualizar(new FacturacionConfigRequest(true, "FA C", 1L), "test"));
        assertThrows(IllegalArgumentException.class,
                () -> service.actualizar(new FacturacionConfigRequest(true, "FAC-", 1L), "test"));
        assertThrows(IllegalArgumentException.class,
                () -> service.actualizar(new FacturacionConfigRequest(true, "ABCDEFGHIJK", 1L), "test"));
        assertThrows(IllegalArgumentException.class,
                () -> service.actualizar(new FacturacionConfigRequest(true, "FAC", -1L), "test"));
    }

}
