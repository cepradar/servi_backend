package com.inventory.repository;

import com.inventory.model.FacturaLogDian;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FacturaLogDianRepository extends JpaRepository<FacturaLogDian, Long> {

    List<FacturaLogDian> findByFacturaIdOrderByFechaIntentoDesc(Long facturaId);

    long countByFacturaId(Long facturaId);
}
