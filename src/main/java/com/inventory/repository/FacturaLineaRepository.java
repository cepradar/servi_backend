package com.inventory.repository;

import com.inventory.model.FacturaLinea;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface FacturaLineaRepository extends JpaRepository<FacturaLinea, Long> {
    List<FacturaLinea> findByFacturaIdOrderByIdAsc(Long facturaId);
}
