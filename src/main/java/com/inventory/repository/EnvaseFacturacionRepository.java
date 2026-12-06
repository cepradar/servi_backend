package com.inventory.repository;

import com.inventory.model.EnvaseFacturacion;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface EnvaseFacturacionRepository extends JpaRepository<EnvaseFacturacion, Long> {
    Optional<EnvaseFacturacion> findByCodigoIgnoreCase(String codigo);
    Optional<EnvaseFacturacion> findFirstByPredeterminadoTrueAndActivoTrue();
    List<EnvaseFacturacion> findAllByOrderByPredeterminadoDescNombreAsc();
    boolean existsByCodigoIgnoreCaseAndIdNot(String codigo, Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT e FROM EnvaseFacturacion e WHERE e.id = :id")
    Optional<EnvaseFacturacion> findByIdForUpdate(@Param("id") Long id);
}
