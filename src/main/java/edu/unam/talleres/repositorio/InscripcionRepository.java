package edu.unam.talleres.repositorio;

import java.util.List;

import edu.unam.talleres.modelo.EstadoInscripcion;
import edu.unam.talleres.modelo.Inscripcion;
import edu.unam.talleres.modelo.Participante;
import edu.unam.talleres.modelo.Taller;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface InscripcionRepository extends JpaRepository<Inscripcion, Long>,
        JpaSpecificationExecutor<Inscripcion> {

    long countByTallerAndEstado(Taller taller, EstadoInscripcion estado);

    boolean existsByTallerAndParticipanteAndEstado(Taller taller, Participante participante,
            EstadoInscripcion estado);

    List<Inscripcion> findByTallerAndEstadoOrderByIdAsc(Taller taller, EstadoInscripcion estado);

    List<Inscripcion> findByEstadoOrderByIdAsc(EstadoInscripcion estado);
}
