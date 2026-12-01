package com.driveacademy.pro.repository;

import com.driveacademy.pro.model.ClasePractica;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

@Repository
public interface ClasePracticaRepository extends JpaRepository<ClasePractica, Long> {

    /*
     * Cruces de horario: dos clases de 1 hora se solapan si la otra empieza
     * estrictamente entre (inicio - 1 h) e (inicio + 1 h). Solo cuentan las PROGRAMADAS.
     */

    @Query("SELECT COUNT(c) > 0 FROM ClasePractica c WHERE c.vehiculo.id = :id "
            + "AND c.estado = 'PROGRAMADA' AND c.fechaHora > :desde AND c.fechaHora < :hasta")
    boolean vehiculoOcupado(@Param("id") Long vehiculoId,
                            @Param("desde") LocalDateTime desde,
                            @Param("hasta") LocalDateTime hasta);

    @Query("SELECT COUNT(c) > 0 FROM ClasePractica c WHERE c.instructor.id = :id "
            + "AND c.estado = 'PROGRAMADA' AND c.fechaHora > :desde AND c.fechaHora < :hasta")
    boolean instructorOcupado(@Param("id") Long instructorId,
                              @Param("desde") LocalDateTime desde,
                              @Param("hasta") LocalDateTime hasta);

    @Query("SELECT COUNT(c) > 0 FROM ClasePractica c WHERE c.estudiante.id = :id "
            + "AND c.estado = 'PROGRAMADA' AND c.fechaHora > :desde AND c.fechaHora < :hasta")
    boolean estudianteOcupado(@Param("id") Long estudianteId,
                              @Param("desde") LocalDateTime desde,
                              @Param("hasta") LocalDateTime hasta);

    /** Clases que consumen horas del saldo (programadas y completadas; las canceladas no). */
    long countByEstudianteIdAndEstadoIn(Long estudianteId, Collection<String> estados);

    List<ClasePractica> findByEstudianteIdOrderByFechaHoraDesc(Long estudianteId);

    List<ClasePractica> findByInstructorIdOrderByFechaHoraDesc(Long instructorId);

    List<ClasePractica> findAllByOrderByFechaHoraDesc();

    long countByEstado(String estado);
}
