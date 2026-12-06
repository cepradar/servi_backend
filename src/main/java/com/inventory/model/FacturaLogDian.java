package com.inventory.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** Bitácora de cada intento de transmisión de una factura a la DIAN / proveedor tecnológico. */
@Entity
@Getter
@Setter
@Table(name = "factura_logs_dian")
public class FacturaLogDian {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "factura_id", nullable = false)
    private Long facturaId;

    @Column(nullable = false)
    private int intentos = 1;

    @Column(name = "peticion_enviada", columnDefinition = "TEXT")
    private String peticionEnviada;

    @Column(name = "respuesta_recibida", columnDefinition = "TEXT")
    private String respuestaRecibida;

    @Column(length = 20)
    private String resultado;

    @Column(name = "fecha_intento", nullable = false)
    private LocalDateTime fechaIntento = LocalDateTime.now();
}
