package com.inventory.repository;

import com.inventory.model.ConfiguracionGlobal;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ConfiguracionGlobalRepository extends JpaRepository<ConfiguracionGlobal, String> {

    /** Busca todos los parámetros cuya clave empieza con un prefijo dado. */
    List<ConfiguracionGlobal> findByClaveStartingWith(String prefijo);

    /** Lee la fila con bloqueo de escritura (SELECT ... FOR UPDATE) hasta el fin de la transacción. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM ConfiguracionGlobal c WHERE c.clave = :clave")
    Optional<ConfiguracionGlobal> findByClaveForUpdate(@Param("clave") String clave);

    /** Consulta escalar: no carga la entidad en el contexto de persistencia, así siempre lee el valor vigente. */
    @Query("SELECT c.valor FROM ConfiguracionGlobal c WHERE c.clave = :clave")
    Optional<String> findValorByClave(@Param("clave") String clave);

    /** Crea el parámetro solo si no existe; seguro ante ejecuciones concurrentes. */
    @Modifying
    @Query(value = "INSERT INTO configuracion_global (clave, valor, descripcion, fecha_modificacion) "
            + "VALUES (:clave, :valor, :descripcion, now()) ON CONFLICT (clave) DO NOTHING", nativeQuery = true)
    int insertarSiNoExiste(@Param("clave") String clave, @Param("valor") String valor,
                           @Param("descripcion") String descripcion);
}
