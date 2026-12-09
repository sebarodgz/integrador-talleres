package edu.unam.talleres.repositorio;

import java.util.Optional;

import edu.unam.talleres.modelo.Participante;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ParticipanteRepository extends JpaRepository<Participante, Long> {

    Optional<Participante> findByDocumento(String documento);
}
