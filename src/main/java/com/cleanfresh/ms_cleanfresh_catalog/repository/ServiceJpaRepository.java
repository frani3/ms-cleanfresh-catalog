package com.cleanfresh.ms_cleanfresh_catalog.repository;

import com.cleanfresh.ms_cleanfresh_catalog.entity.ServiceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ServiceJpaRepository extends JpaRepository<ServiceEntity, Long> {

    List<ServiceEntity> findAllByOrderByIdAsc();

    List<ServiceEntity> findByDisponibleTrueOrderByIdAsc();

    Optional<ServiceEntity> findByNombreIgnoreCase(String nombre);

    boolean existsByNombreIgnoreCase(String nombre);

    /**
     * Descuenta 1 cupo de forma atómica: la condición {@code cupos > 0} va en el mismo UPDATE, así dos aceptaciones
     * simultáneas con un solo cupo no pueden ganar las dos. Devuelve cuántas filas cambió (0 = sin cupos).
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "UPDATE servicio_cupos SET cupos = cupos - 1 WHERE servicio_id = :servicioId AND sucursal = :sucursal AND cupos > 0",
            nativeQuery = true)
    int reservarCupo(@Param("servicioId") Long servicioId, @Param("sucursal") String sucursal);

    /** Devuelve 1 cupo (al cancelar una orden que ya lo había descontado). Devuelve cuántas filas cambió. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "UPDATE servicio_cupos SET cupos = cupos + 1 WHERE servicio_id = :servicioId AND sucursal = :sucursal",
            nativeQuery = true)
    int devolverCupo(@Param("servicioId") Long servicioId, @Param("sucursal") String sucursal);
}
