package edu.unam.talleres.repositorio;

import java.util.List;

import edu.unam.talleres.modelo.EstadoInscripcion;
import edu.unam.talleres.modelo.Inscripcion;
import edu.unam.talleres.modelo.Participante;
import edu.unam.talleres.modelo.Taller;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface InscripcionRepository extends JpaRepository<Inscripcion, Long>,
        JpaSpecificationExecutor<Inscripcion> {

    long countByTallerAndEstado(Taller taller, EstadoInscripcion estado);

    boolean existsByTallerAndParticipanteAndEstado(Taller taller, Participante participante,
            EstadoInscripcion estado);

    List<Inscripcion> findByTallerAndEstadoOrderByIdAsc(Taller taller, EstadoInscripcion estado);

    List<Inscripcion> findByEstadoOrderByIdAsc(EstadoInscripcion estado);

    // UC-007 BR-004 / UC-007 BR-005: todas las inscripciones del participante, ordenadas por
    // la fecha de inicio del taller de la más reciente a la más antigua y, ante fechas de
    // inicio iguales, por el nombre del taller.
    @EntityGraph(attributePaths = "taller")
    List<Inscripcion> findByParticipanteOrderByTallerFechaDescTallerNombreAsc(
            Participante participante);
}
