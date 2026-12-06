package com.inventory.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public class CheckoutItemRequest {

    @NotBlank
    @Size(max = 255)
    private String productId;

    @NotNull
    @Min(1)
    @Max(99)
    private Integer quantity;

    @NotNull
    @DecimalMin("0.00")
    private BigDecimal expectedUnitPrice;

    public String getProductId() { return productId; }
    public void setProductId(String productId) { this.productId = productId; }
    public Integer getQuantity() { return quantity; }
    public void setQuantity(Integer quantity) { this.quantity = quantity; }
    public BigDecimal getExpectedUnitPrice() { return expectedUnitPrice; }
    public void setExpectedUnitPrice(BigDecimal expectedUnitPrice) { this.expectedUnitPrice = expectedUnitPrice; }
}
