package com.inventory.dto;

/** Configuración de facturación expuesta al panel de administración. */
public record FacturacionConfigDto(
        boolean habilitada,
        String prefijo,
        long ultimoConsecutivo,
        long consecutivoMinimo,
        long proximoNumero,
        String proximaFactura,
        long rangoDesde,
        long rangoHasta) {
}
