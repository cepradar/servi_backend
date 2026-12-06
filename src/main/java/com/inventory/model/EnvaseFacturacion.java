package com.inventory.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "envases_facturacion")
public class EnvaseFacturacion {

    public enum Ambiente { PRUEBAS, PRODUCCION }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 30)
    private String codigo;

    @Column(nullable = false, length = 120)
    private String nombre;

    @Column(name = "razon_social", nullable = false, length = 160)
    private String razonSocial;

    @Column(nullable = false, length = 30)
    private String nit;

    @Column(length = 200)
    private String direccion;

    @Column(length = 100)
    private String ciudad;

    @Column(length = 30)
    private String telefono;

    @Column(length = 120)
    private String correo;

    @Column(name = "responsabilidad_fiscal", length = 120)
    private String responsabilidadFiscal;

    @Column(name = "prefijo", nullable = false, length = 10)
    private String prefijo;

    @Column(name = "consecutivo", nullable = false)
    private long consecutivo;

    @Column(name = "rango_desde", nullable = false)
    private long rangoDesde = 1;

    @Column(name = "rango_hasta", nullable = false)
    private long rangoHasta = 999999999;

    @Column(name = "resolucion_numero", length = 40)
    private String resolucionNumero;

    @Column(name = "resolucion_fecha")
    private LocalDate resolucionFecha;

    @Column(name = "vigencia_desde")
    private LocalDate vigenciaDesde;

    @Column(name = "vigencia_hasta")
    private LocalDate vigenciaHasta;

    @Column(name = "vigencia_meses")
    private Integer vigenciaMeses = 12;

    @Column(name = "clave_tecnica", length = 200)
    private String claveTecnica;

    @Enumerated(EnumType.STRING)
    @Column(name = "ambiente", length = 20, nullable = false)
    private Ambiente ambiente = Ambiente.PRUEBAS;

    @Column(nullable = false)
    private boolean habilitado = true;

    @Column(nullable = false)
    private boolean activo = true;

    @Column(name = "predeterminado", nullable = false)
    private boolean predeterminado;

    @Column(name = "fecha_creacion", nullable = false, updatable = false)
    private LocalDateTime fechaCreacion;

    @Column(name = "fecha_actualizacion", nullable = false)
    private LocalDateTime fechaActualizacion;

    @PrePersist
    void onCreate() {
        fechaCreacion = LocalDateTime.now();
        fechaActualizacion = fechaCreacion;
    }

    @PreUpdate
    void onUpdate() {
        fechaActualizacion = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public String getRazonSocial() { return razonSocial; }
    public void setRazonSocial(String razonSocial) { this.razonSocial = razonSocial; }
    public String getNit() { return nit; }
    public void setNit(String nit) { this.nit = nit; }
    public String getDireccion() { return direccion; }
    public void setDireccion(String direccion) { this.direccion = direccion; }
    public String getCiudad() { return ciudad; }
    public void setCiudad(String ciudad) { this.ciudad = ciudad; }
    public String getTelefono() { return telefono; }
    public void setTelefono(String telefono) { this.telefono = telefono; }
    public String getCorreo() { return correo; }
    public void setCorreo(String correo) { this.correo = correo; }
    public String getResponsabilidadFiscal() { return responsabilidadFiscal; }
    public void setResponsabilidadFiscal(String responsabilidadFiscal) { this.responsabilidadFiscal = responsabilidadFiscal; }
    public String getPrefijo() { return prefijo; }
    public void setPrefijo(String prefijo) { this.prefijo = prefijo; }
    public long getConsecutivo() { return consecutivo; }
    public void setConsecutivo(long consecutivo) { this.consecutivo = consecutivo; }
    public long getRangoDesde() { return rangoDesde; }
    public void setRangoDesde(long rangoDesde) { this.rangoDesde = rangoDesde; }
    public long getRangoHasta() { return rangoHasta; }
    public void setRangoHasta(long rangoHasta) { this.rangoHasta = rangoHasta; }
    public String getResolucionNumero() { return resolucionNumero; }
    public void setResolucionNumero(String resolucionNumero) { this.resolucionNumero = resolucionNumero; }
    public LocalDate getResolucionFecha() { return resolucionFecha; }
    public void setResolucionFecha(LocalDate resolucionFecha) { this.resolucionFecha = resolucionFecha; }
    public LocalDate getVigenciaDesde() { return vigenciaDesde; }
    public void setVigenciaDesde(LocalDate vigenciaDesde) { this.vigenciaDesde = vigenciaDesde; }
    public LocalDate getVigenciaHasta() { return vigenciaHasta; }
    public void setVigenciaHasta(LocalDate vigenciaHasta) { this.vigenciaHasta = vigenciaHasta; }
    public Integer getVigenciaMeses() { return vigenciaMeses; }
    public void setVigenciaMeses(Integer vigenciaMeses) { this.vigenciaMeses = vigenciaMeses; }
    public String getClaveTecnica() { return claveTecnica; }
    public void setClaveTecnica(String claveTecnica) { this.claveTecnica = claveTecnica; }
    public Ambiente getAmbiente() { return ambiente; }
    public void setAmbiente(Ambiente ambiente) { this.ambiente = ambiente; }
    public boolean isHabilitado() { return habilitado; }
    public void setHabilitado(boolean habilitado) { this.habilitado = habilitado; }
    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }
    public boolean isPredeterminado() { return predeterminado; }
    public void setPredeterminado(boolean predeterminado) { this.predeterminado = predeterminado; }
    public LocalDateTime getFechaCreacion() { return fechaCreacion; }
    public LocalDateTime getFechaActualizacion() { return fechaActualizacion; }
}
