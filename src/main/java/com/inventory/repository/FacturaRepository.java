package com.inventory.repository;

import com.inventory.model.Factura;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FacturaRepository extends JpaRepository<Factura, Long> {

    @Query("SELECT f FROM Factura f WHERE f.fechaExpedicion >= :desde AND f.fechaExpedicion < :hasta "
            + "AND (:estado = '' OR f.estadoDian = :estado) ORDER BY f.id DESC")
    java.util.List<Factura> buscar(@Param("estado") String estado,
                                   @Param("desde") java.time.LocalDateTime desde,
                                   @Param("hasta") java.time.LocalDateTime hasta);

        @Query("SELECT f FROM Factura f WHERE f.fechaExpedicion >= :desde AND f.fechaExpedicion < :hasta "
            + "AND (:estado = '' OR f.estadoDian = :estado) "
            + "AND ((f.tipoOrigen = 'VENTA_DIRECTA' AND EXISTS (SELECT v.id FROM Venta v WHERE v.id = f.origenId AND v.usuario.username = :username)) "
            + "OR (f.tipoOrigen <> 'VENTA_DIRECTA' AND EXISTS (SELECT o.id FROM OrdenDeServicio o WHERE o.id = f.origenId AND o.tecnicoAsignado.username = :username))) "
            + "ORDER BY f.id DESC")
        java.util.List<Factura> buscarParaTecnico(@Param("estado") String estado,
            @Param("desde") java.time.LocalDateTime desde, @Param("hasta") java.time.LocalDateTime hasta,
            @Param("username") String username);

        @Query("SELECT COUNT(f) > 0 FROM Factura f WHERE f.id = :id AND "
            + "((f.tipoOrigen = 'VENTA_DIRECTA' AND EXISTS (SELECT v.id FROM Venta v WHERE v.id = f.origenId AND v.usuario.username = :username)) "
            + "OR (f.tipoOrigen <> 'VENTA_DIRECTA' AND EXISTS (SELECT o.id FROM OrdenDeServicio o WHERE o.id = f.origenId AND o.tecnicoAsignado.username = :username)))")
        boolean perteneceATecnico(@Param("id") Long id, @Param("username") String username);

    @Query("SELECT COALESCE(MAX(f.numero), 0) FROM Factura f WHERE f.prefijo = :prefijo")
    long maxNumero(@Param("prefijo") String prefijo);

    @Query("SELECT COALESCE(MAX(f.numero), 0) FROM Factura f WHERE f.envaseFacturacion.id = :envaseId AND f.prefijo = :prefijo")
    long maxNumeroEnvase(@Param("envaseId") Long envaseId, @Param("prefijo") String prefijo);
}
