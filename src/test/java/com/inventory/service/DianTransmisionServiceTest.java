package com.inventory.service;

import com.inventory.model.Factura;
import com.inventory.model.FacturaLogDian;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DianTransmisionServiceTest {

    @Test
    void respuestaHttpNoPruebaValidacionDian() {
        Factura factura = new Factura();
        FacturaLogDian log = new FacturaLogDian();

        DianTransmisionService.registrarRespuesta(200, "no aprobado", factura, log);

        assertEquals("ENVIADA", factura.getEstadoDian());
        assertEquals("SIN_VALIDAR", log.getResultado());
    }

    @Test
    void errorHttpNoSeInterpretaComoRechazoDian() {
        Factura factura = new Factura();
        FacturaLogDian log = new FacturaLogDian();

        DianTransmisionService.registrarRespuesta(400, "error", factura, log);

        assertEquals("ERROR_DIAN", factura.getEstadoDian());
        assertEquals("ERROR", log.getResultado());
    }
}