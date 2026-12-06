package com.inventory.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Maestro de facturación electrónica: un único consecutivo fiscal por OS (con o sin ventas) o venta directa. */
@Entity
@Getter
@Setter
@Table(name = "facturas")
public class Factura {

    public static final String ORIGEN_OS_CON_VENTA = "ORDEN_SERVICIO_CON_VENTA";
    public static final String ORIGEN_OS_PURO = "ORDEN_SERVICIO_PURO";
    public static final String ORIGEN_VENTA_DIRECTA = "VENTA_DIRECTA";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_factura")
    private Long id;

    @Column(name = "consecutivo_dian", length = 20, nullable = false)
    private String consecutivoDian;

    @Column(length = 10, nullable = false)
    private String prefijo;

    @Column(nullable = false)
    private Long numero;

    @Column(name = "resolucion_numero", length = 30, nullable = false)
    private String resolucionNumero;

    @Column(length = 128)
    private String cufe;

    @Column(name = "qr_code", columnDefinition = "TEXT")
    private String qrCode;

    @Column(name = "tipo_origen", length = 30, nullable = false)
    private String tipoOrigen;

    @Column(name = "origen_id", length = 30, nullable = false)
    private String origenId;

    @Column(name = "cliente_id")
    private Long clienteId;

    @Column(name = "codigo_sede", length = 10)
    private String codigoSede;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "envase_facturacion_id")
    private EnvaseFacturacion envaseFacturacion;

    @Column(name = "emisor_razon_social", length = 160)
    private String emisorRazonSocial;

    @Column(name = "emisor_nit", length = 30)
    private String emisorNit;

    @Column(name = "emisor_direccion", length = 200)
    private String emisorDireccion;

    @Column(name = "emisor_ciudad", length = 100)
    private String emisorCiudad;

    @Column(name = "emisor_telefono", length = 30)
    private String emisorTelefono;

    @Column(name = "emisor_correo", length = 120)
    private String emisorCorreo;

    @Column(name = "emisor_responsabilidad_fiscal", length = 120)
    private String emisorResponsabilidadFiscal;

    @Column(name = "resolucion_fecha")
    private LocalDate resolucionFecha;

    @Column(name = "rango_desde")
    private Long rangoDesde;

    @Column(name = "rango_hasta")
    private Long rangoHasta;

    @Column(name = "vigencia_meses")
    private Integer vigenciaMeses;

    @Column(name = "fecha_expedicion", nullable = false)
    private LocalDateTime fechaExpedicion;

    @Column(name = "fecha_vencimiento")
    private LocalDate fechaVencimiento;

    @Column(name = "forma_pago", length = 20, nullable = false)
    private String formaPago = "CONTADO";

    @Column(name = "medio_pago", length = 30)
    private String medioPago;

    @Column(precision = 14, scale = 2, nullable = false)
    private BigDecimal subtotal = BigDecimal.ZERO;

    @Column(precision = 14, scale = 2, nullable = false)
    private BigDecimal descuentos = BigDecimal.ZERO;

    @Column(precision = 14, scale = 2, nullable = false)
    private BigDecimal iva = BigDecimal.ZERO;

    @Column(precision = 14, scale = 2, nullable = false)
    private BigDecimal total = BigDecimal.ZERO;

    @Column(name = "estado_dian", length = 20, nullable = false)
    private String estadoDian = "PENDIENTE";

    @Column(name = "xml_firmado", columnDefinition = "TEXT")
    private String xmlFirmado;

    @Column(name = "xml_firmado_ok", nullable = false, columnDefinition = "boolean default false")
    private boolean xmlFirmadoOk = false;

    @Column(name = "mensaje_dian", columnDefinition = "TEXT")
    private String mensajeDian;

    @Column(name = "track_id", length = 80)
    private String trackId;

    @Column(name = "fecha_envio_dian")
    private LocalDateTime fechaEnvioDian;
}
