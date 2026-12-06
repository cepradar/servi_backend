package com.inventory.repository;

import com.inventory.model.FacturaDetalleOrigen;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FacturaDetalleOrigenRepository extends JpaRepository<FacturaDetalleOrigen, Long> {

    Optional<FacturaDetalleOrigen> findFirstByOrdenDeServicioId(String ordenDeServicioId);

    Optional<FacturaDetalleOrigen> findFirstByVentaId(String ventaId);

    boolean existsByVentaId(String ventaId);

    List<FacturaDetalleOrigen> findByFacturaId(Long facturaId);
}
