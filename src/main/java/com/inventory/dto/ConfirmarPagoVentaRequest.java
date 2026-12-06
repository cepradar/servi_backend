package com.inventory.dto;

import jakarta.validation.constraints.NotBlank;

public class ConfirmarPagoVentaRequest {

    @NotBlank
    private String formaPago;

    private boolean emitirFacturaElectronica;

    public String getFormaPago() {
        return formaPago;
    }

    public void setFormaPago(String formaPago) {
        this.formaPago = formaPago;
    }

    public boolean isEmitirFacturaElectronica() { return emitirFacturaElectronica; }
    public void setEmitirFacturaElectronica(boolean emitirFacturaElectronica) {
        this.emitirFacturaElectronica = emitirFacturaElectronica;
    }
}
