package com.inventory.repository;

import com.inventory.model.Venta;
import com.inventory.model.EstadoFacturacion;
import com.inventory.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface VentaRepository extends JpaRepository<Venta, String> {

    java.util.Optional<Venta> findByCheckoutKey(String checkoutKey);

        List<Venta> findByCliente_IdAndUsuario_UsernameAndCheckoutKeyIsNotNullOrderByFechaDesc(
            Long clienteId, String username);

        List<Venta> findBySedeCodigoSedeAndFechaBetweenAndActivoTrue(String codigoSede,
                                                                      LocalDateTime fechaInicio,
                                                                      LocalDateTime fechaFin);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT v FROM Venta v WHERE v.id = :id")
    java.util.Optional<Venta> findByIdForUpdate(@Param("id") String id);
    

    
    List<Venta> findByUsuario(User usuario);
    
    @Query("SELECT DISTINCT v FROM Venta v JOIN v.detalles vd WHERE vd.product.id = :productId ORDER BY v.fecha DESC")
    List<Venta> findVentasByProductId(@Param("productId") String productId);

    @Query("SELECT DISTINCT v FROM Venta v JOIN v.detalles vd WHERE vd.product.id = :productId AND v.usuario.username = :username ORDER BY v.fecha DESC")
    List<Venta> findVentasByProductIdAndUsername(@Param("productId") String productId, @Param("username") String username);
    
    @Query("SELECT v FROM Venta v WHERE v.usuario.username = :username ORDER BY v.fecha DESC")
    List<Venta> findVentasByUsuarioUsername(@Param("username") String username);
    
    @Query("SELECT v FROM Venta v WHERE v.fecha BETWEEN :fechaInicio AND :fechaFin ORDER BY v.fecha DESC")
    List<Venta> findVentasByFechaRango(@Param("fechaInicio") LocalDateTime fechaInicio, 
                                      @Param("fechaFin") LocalDateTime fechaFin);

    @Query("SELECT v FROM Venta v WHERE v.fecha BETWEEN :fechaInicio AND :fechaFin AND v.usuario.username = :username ORDER BY v.fecha DESC")
    List<Venta> findVentasByFechaRangoAndUsername(@Param("fechaInicio") LocalDateTime fechaInicio,
                                                  @Param("fechaFin") LocalDateTime fechaFin,
                                                  @Param("username") String username);

    /**
     * Ventas agregadas por día (day, total)
     */
    @Query(value = "SELECT DATE(v.fecha) as day, SUM(vd.subtotal) as total FROM venta v JOIN venta_detalle vd ON vd.venta_id = v.id WHERE v.fecha BETWEEN :fechaInicio AND :fechaFin GROUP BY DATE(v.fecha) ORDER BY DATE(v.fecha)", nativeQuery = true)
    List<Object[]> findSalesSumByDayNative(@Param("fechaInicio") LocalDateTime fechaInicio, @Param("fechaFin") LocalDateTime fechaFin);

    @Query(value = "SELECT SUM(vd.subtotal) FROM venta v JOIN venta_detalle vd ON vd.venta_id = v.id JOIN orden_de_servicio o ON v.orden_de_servicio_id = o.id WHERE o.tecnico_asignado_username = :username AND v.fecha BETWEEN :fechaInicio AND :fechaFin", nativeQuery = true)
    java.math.BigDecimal sumVentasByTecnicoAndDateRange(@Param("username") String username, @Param("fechaInicio") LocalDateTime fechaInicio, @Param("fechaFin") LocalDateTime fechaFin);
    
    @Query("SELECT v FROM Venta v WHERE LOWER(CONCAT(v.cliente.nombre, ' ', v.cliente.apellido)) LIKE LOWER(CONCAT('%', :nombre, '%')) ORDER BY v.fecha DESC")
    List<Venta> findVentasByNombreComprador(@Param("nombre") String nombre);

    @Query("SELECT v FROM Venta v WHERE LOWER(CONCAT(v.cliente.nombre, ' ', v.cliente.apellido)) LIKE LOWER(CONCAT('%', :nombre, '%')) AND v.usuario.username = :username ORDER BY v.fecha DESC")
    List<Venta> findVentasByNombreCompradorAndUsername(@Param("nombre") String nombre, @Param("username") String username);

    List<Venta> findByOrdenDeServicioId(String ordenDeServicioId);
    List<Venta> findByEstadoFacturacionInAndOrdenDeServicioIdIsNullOrderByFechaDesc(List<EstadoFacturacion> estados);

    @Query("SELECT v.ordenDeServicioId AS ordenDeServicioId, v.id AS id FROM Venta v WHERE v.ordenDeServicioId IN :ordenIds")
    List<VentaOrdenRelacionProjection> findIdsByOrdenDeServicioIdIn(@Param("ordenIds") List<String> ordenIds);

    interface VentaOrdenRelacionProjection {
        String getOrdenDeServicioId();
        String getId();
    }

    @Query("SELECT v FROM Venta v WHERE v.ordenDeServicioId = :ordenId AND v.estado = 'ABIERTA' ORDER BY v.fecha DESC")
    List<Venta> findOpenVentasByOrdenDeServicioId(@Param("ordenId") String ordenId);
}
