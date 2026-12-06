package com.inventory.dto;

import java.math.BigDecimal;

public record LineaFacturableDto(
        String tipoItem,
        String codigo,
        String descripcion,
        BigDecimal cantidad,
        BigDecimal precioUnitario,
        BigDecimal porcentajeIva,
        BigDecimal subtotal,
        BigDecimal valorIva,
        BigDecimal total) {
}
