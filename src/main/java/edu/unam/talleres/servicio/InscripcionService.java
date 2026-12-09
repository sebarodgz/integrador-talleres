package edu.unam.talleres.servicio;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import edu.unam.talleres.dto.TallerOpcion;
import edu.unam.talleres.modelo.ConflictoDeConcurrenciaException;
import edu.unam.talleres.modelo.EstadoInscripcion;
import edu.unam.talleres.modelo.Inscripcion;
import edu.unam.talleres.modelo.InscripcionException;
import edu.unam.talleres.modelo.Participante;
import edu.unam.talleres.modelo.Taller;
import edu.unam.talleres.repositorio.InscripcionRepository;
import edu.unam.talleres.repositorio.ParticipanteRepository;
import edu.unam.talleres.repositorio.TallerRepository;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class InscripcionService {

    private final TallerRepository talleres;

    private final InscripcionRepository inscripciones;

    private final ParticipanteRepository participantes;

    private final Clock clock;

    private final TransactionTemplate transactionTemplate;

    public InscripcionService(TallerRepository talleres, InscripcionRepository inscripciones,
            ParticipanteRepository participantes, Clock clock,
            TransactionTemplate transactionTemplate) {
        this.talleres = talleres;
        this.inscripciones = inscripciones;
        this.participantes = participantes;
        this.clock = clock;
        this.transactionTemplate = transactionTemplate;
    }

    @Transactional(readOnly = true)
    public List<TallerOpcion> talleres() {
        // ADR-009: la fecha actual sale del reloj inyectado de la aplicación.
        LocalDate hoy = LocalDate.now(clock);
        // UC-002 BR-005: solo se ofrecen los talleres con inscripción abierta.
        return talleres.findAllByOrderByIdAsc().stream()
                .filter(taller -> taller.inscripcionAbierta(hoy))
                .map(taller -> new TallerOpcion(taller.getId(), taller.getNombre()))
                .toList();
    }

    public void inscribir(Long tallerId, String nombre, String documento) {
        // ADR-009: la fecha actual sale del reloj inyectado de la aplicación.
        LocalDate hoy = LocalDate.now(clock);
        try {
            transactionTemplate.executeWithoutResult(status -> {
                // UC-002 BR-001: el taller es obligatorio.
                if (tallerId == null) {
                    throw new InscripcionException("El taller es obligatorio.");
                }
                Taller taller = talleres.buscarParaInscribir(tallerId)
                        .orElseThrow(() -> new InscripcionException("El taller elegido no es válido."));
                String documentoLimpio = documento == null ? "" : documento.strip();
                // UC-002 BR-006: el participante se identifica por su documento; si ya
                // existe se reutiliza y se actualiza su nombre, si no se crea.
                Participante participante = participantes.findByDocumento(documentoLimpio)
                        .map(existente -> {
                            existente.actualizarNombre(nombre);
                            return existente;
                        })
                        .orElseGet(() -> participantes.save(new Participante(nombre, documentoLimpio)));
                long vigentes = inscripciones.countByTallerAndEstado(taller, EstadoInscripcion.VIGENTE);
                boolean duplicado = inscripciones.existsByTallerAndParticipanteAndEstado(taller,
                        participante, EstadoInscripcion.VIGENTE);
                inscripciones.save(taller.inscribir(participante, vigentes, duplicado, hoy));
            });
        } catch (OptimisticLockingFailureException ex) {
            // UC-002 A6: el taller cambió durante la confirmación y la inscripción no quedó hecha.
            throw new ConflictoDeConcurrenciaException(
                    "El taller cambió y la inscripción no quedó hecha.", ex);
        }
    }
}
