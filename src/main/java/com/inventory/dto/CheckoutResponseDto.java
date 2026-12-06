package com.inventory.dto;

import com.inventory.model.Venta;
import com.inventory.model.VentaDetalle;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public class CheckoutResponseDto {

    private final String reference;
    private final LocalDateTime date;
    private final String status;
    private final BigDecimal total;
    private final List<CheckoutLineDto> items;

    public CheckoutResponseDto(Venta sale) {
        this.reference = sale.getId();
        this.date = sale.getFecha();
        this.status = sale.getEstado();
        this.total = sale.getTotalVenta();
        this.items = sale.getDetalles().stream()
                .map(CheckoutLineDto::new)
                .toList();
    }

    public String getReference() { return reference; }
    public LocalDateTime getDate() { return date; }
    public String getStatus() { return status; }
    public BigDecimal getTotal() { return total; }
    public List<CheckoutLineDto> getItems() { return items; }

    public static class CheckoutLineDto {
        private final String productId;
        private final String productName;
        private final int quantity;
        private final BigDecimal unitPrice;
        private final BigDecimal subtotal;

        CheckoutLineDto(VentaDetalle detail) {
            this.productId = detail.getProduct().getId();
            this.productName = detail.getProduct().getName();
            this.quantity = detail.getCantidad();
            this.unitPrice = detail.getPrecioUnitario();
            this.subtotal = detail.getSubtotal();
        }

        public String getProductId() { return productId; }
        public String getProductName() { return productName; }
        public int getQuantity() { return quantity; }
        public BigDecimal getUnitPrice() { return unitPrice; }
        public BigDecimal getSubtotal() { return subtotal; }
    }
}
