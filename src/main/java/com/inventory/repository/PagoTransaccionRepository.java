package com.inventory.repository;

import com.inventory.model.PagoTransaccion;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface PagoTransaccionRepository extends JpaRepository<PagoTransaccion, Long> {

    Optional<PagoTransaccion> findByClaveIdempotencia(String claveIdempotencia);

    Optional<PagoTransaccion> findByProveedorAndReferenciaComercio(String proveedor, String referenciaComercio);

    Optional<PagoTransaccion> findFirstByVenta_IdOrderByIdDesc(String ventaId);

    Optional<PagoTransaccion> findFirstByOrdenDeServicio_IdOrderByIdDesc(String ordenId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM PagoTransaccion p WHERE p.id = :id")
    Optional<PagoTransaccion> findByIdForUpdate(@Param("id") Long id);
}
