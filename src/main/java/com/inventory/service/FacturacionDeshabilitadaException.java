package com.inventory.service;

/** Se lanza al intentar emitir una factura nueva mientras el módulo de facturación está desactivado. */
public class FacturacionDeshabilitadaException extends RuntimeException {

    public FacturacionDeshabilitadaException() {
        super("La facturación está desactivada. Actívala en Configuración → Misceláneas → Configuración de facturación.");
    }

    public FacturacionDeshabilitadaException(String message) {
        super(message);
    }
}
