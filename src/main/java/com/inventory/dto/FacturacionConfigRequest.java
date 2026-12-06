package com.inventory.dto;

/** Cambios solicitados sobre la configuración de facturación. */
public record FacturacionConfigRequest(Boolean habilitada, String prefijo, Long consecutivo) {
}
