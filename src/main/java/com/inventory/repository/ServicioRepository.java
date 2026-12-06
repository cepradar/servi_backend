package com.inventory.repository;

import com.inventory.model.Servicio;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ServicioRepository extends JpaRepository<Servicio, Long> {
    boolean existsByCodigo(String codigo);
    Optional<Servicio> findByCodigo(String codigo);
    Optional<Servicio> findByNombreIgnoreCaseAndActivoTrue(String nombre);
    List<Servicio> findByActivoTrue();
    List<Servicio> findByCategoriaNombreIgnoreCase(String nombre);
    List<Servicio> findByActivoTrueOrderByNombreAsc();

    @Query("SELECT s FROM Servicio s WHERE s.activo = true " +
            "AND (s.categoriaElectrodomestico IS NULL " +
            "OR LOWER(s.categoriaElectrodomestico.nombre) = LOWER(:tipoElectrodomestico)) " +
            "ORDER BY s.nombre")
    List<Servicio> findActivosParaElectrodomestico(
            @Param("tipoElectrodomestico") String tipoElectrodomestico);
}
