package com.inventory.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** Vincula una factura con la OS y/o con cada venta que la componen. */
@Entity
@Getter
@Setter
@Table(name = "factura_detalles_origen")
public class FacturaDetalleOrigen {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "id_factura", nullable = false)
    private Factura factura;

    @Column(name = "orden_de_servicio_id", length = 25)
    private String ordenDeServicioId;

    @Column(name = "venta_id", length = 30)
    private String ventaId;
}
