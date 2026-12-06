package com.inventory.exception;

public class CheckoutPriceChangedException extends RuntimeException {

    public CheckoutPriceChangedException(String productId) {
        super("El precio del producto " + productId + " cambió. Actualiza el carrito antes de confirmar.");
    }
}
