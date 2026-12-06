package com.inventory.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "pago_transaccion")
public class PagoTransaccion {

    public enum Estado {
        CREATING, PENDING, UNCERTAIN, APPROVED, REJECTED, EXPIRED, CANCELLED, FAILED;

        /** Estados que bloquean un nuevo cobro para la misma venta. */
        public boolean isActive() {
            return this == CREATING || this == PENDING || this == UNCERTAIN || this == APPROVED;
        }

        /** Estados que ya no deben cambiar por consultas o notificaciones posteriores. */
        public boolean isFinal() {
            return !(this == CREATING || this == PENDING || this == UNCERTAIN);
        }
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "venta_id", foreignKey = @ForeignKey(name = "fk_pago_transaccion_venta"))
    private Venta venta;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "orden_de_servicio_id", foreignKey = @ForeignKey(name = "fk_pago_transaccion_orden"))
    private OrdenDeServicio ordenDeServicio;

    @Column(name = "proveedor", length = 20, nullable = false)
    private String proveedor;

    @Column(name = "referencia_comercio", length = 36, nullable = false)
    private String referenciaComercio;

    @Column(name = "clave_idempotencia", length = 36, nullable = false)
    private String claveIdempotencia;

    @Column(name = "referencia_externa", length = 100)
    private String referenciaExterna;

    @Enumerated(EnumType.STRING)
    @Column(name = "estado", length = 20, nullable = false)
    private Estado estado;

    @Column(name = "monto", precision = 12, scale = 2, nullable = false)
    private BigDecimal monto;

    @Column(name = "moneda", length = 3, nullable = false)
    private String moneda = "COP";

    @Column(name = "telefono_ultimos4", length = 4)
    private String telefonoUltimos4;

    @Column(name = "codigo_resultado", length = 60)
    private String codigoResultado;

    @Column(name = "requiere_revision", nullable = false)
    private boolean requiereRevision;

    @Column(name = "intentos_consulta", nullable = false)
    private int intentosConsulta;

    @Column(name = "creado_en", nullable = false)
    private LocalDateTime creadoEn;

    @Column(name = "actualizado_en", nullable = false)
    private LocalDateTime actualizadoEn;

    @Column(name = "expira_en")
    private LocalDateTime expiraEn;

    @Column(name = "ultima_consulta_en")
    private LocalDateTime ultimaConsultaEn;

    @Column(name = "resuelto_en")
    private LocalDateTime resueltoEn;

    public Long getId() { return id; }
    public Venta getVenta() { return venta; }
    public void setVenta(Venta venta) { this.venta = venta; }
    public OrdenDeServicio getOrdenDeServicio() { return ordenDeServicio; }
    public void setOrdenDeServicio(OrdenDeServicio ordenDeServicio) { this.ordenDeServicio = ordenDeServicio; }
    public String getProveedor() { return proveedor; }
    public void setProveedor(String proveedor) { this.proveedor = proveedor; }
    public String getReferenciaComercio() { return referenciaComercio; }
    public void setReferenciaComercio(String referenciaComercio) { this.referenciaComercio = referenciaComercio; }
    public String getClaveIdempotencia() { return claveIdempotencia; }
    public void setClaveIdempotencia(String claveIdempotencia) { this.claveIdempotencia = claveIdempotencia; }
    public String getReferenciaExterna() { return referenciaExterna; }
    public void setReferenciaExterna(String referenciaExterna) { this.referenciaExterna = referenciaExterna; }
    public Estado getEstado() { return estado; }
    public void setEstado(Estado estado) { this.estado = estado; }
    public BigDecimal getMonto() { return monto; }
    public void setMonto(BigDecimal monto) { this.monto = monto; }
    public String getMoneda() { return moneda; }
    public void setMoneda(String moneda) { this.moneda = moneda; }
    public String getTelefonoUltimos4() { return telefonoUltimos4; }
    public void setTelefonoUltimos4(String telefonoUltimos4) { this.telefonoUltimos4 = telefonoUltimos4; }
    public String getCodigoResultado() { return codigoResultado; }
    public void setCodigoResultado(String codigoResultado) { this.codigoResultado = codigoResultado; }
    public boolean isRequiereRevision() { return requiereRevision; }
    public void setRequiereRevision(boolean requiereRevision) { this.requiereRevision = requiereRevision; }
    public int getIntentosConsulta() { return intentosConsulta; }
    public void setIntentosConsulta(int intentosConsulta) { this.intentosConsulta = intentosConsulta; }
    public LocalDateTime getCreadoEn() { return creadoEn; }
    public void setCreadoEn(LocalDateTime creadoEn) { this.creadoEn = creadoEn; }
    public LocalDateTime getActualizadoEn() { return actualizadoEn; }
    public void setActualizadoEn(LocalDateTime actualizadoEn) { this.actualizadoEn = actualizadoEn; }
    public LocalDateTime getExpiraEn() { return expiraEn; }
    public void setExpiraEn(LocalDateTime expiraEn) { this.expiraEn = expiraEn; }
    public LocalDateTime getUltimaConsultaEn() { return ultimaConsultaEn; }
    public void setUltimaConsultaEn(LocalDateTime ultimaConsultaEn) { this.ultimaConsultaEn = ultimaConsultaEn; }
    public LocalDateTime getResueltoEn() { return resueltoEn; }
    public void setResueltoEn(LocalDateTime resueltoEn) { this.resueltoEn = resueltoEn; }
}
