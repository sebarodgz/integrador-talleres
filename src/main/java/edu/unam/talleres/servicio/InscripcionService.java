package edu.unam.talleres.servicio;

import java.util.List;

import edu.unam.talleres.dto.TallerOpcion;
import edu.unam.talleres.modelo.ConflictoDeConcurrenciaException;
import edu.unam.talleres.modelo.EstadoInscripcion;
import edu.unam.talleres.modelo.Inscripcion;
import edu.unam.talleres.modelo.InscripcionException;
import edu.unam.talleres.modelo.Taller;
import edu.unam.talleres.repositorio.InscripcionRepository;
import edu.unam.talleres.repositorio.TallerRepository;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class InscripcionService {

    private final TallerRepository talleres;

    private final InscripcionRepository inscripciones;

    private final TransactionTemplate transactionTemplate;

    public InscripcionService(TallerRepository talleres, InscripcionRepository inscripciones,
            TransactionTemplate transactionTemplate) {
        this.talleres = talleres;
        this.inscripciones = inscripciones;
        this.transactionTemplate = transactionTemplate;
    }

    @Transactional(readOnly = true)
    public List<TallerOpcion> talleres() {
        return talleres.findAllByOrderByIdAsc().stream()
                .map(taller -> new TallerOpcion(taller.getId(), taller.getNombre()))
                .toList();
    }

    public void inscribir(Long tallerId, String nombre, String documento) {
        try {
            transactionTemplate.executeWithoutResult(status -> {
                // UC-002 BR-001: el taller es obligatorio.
                if (tallerId == null) {
                    throw new InscripcionException("El taller es obligatorio.");
                }
                Taller taller = talleres.buscarParaInscribir(tallerId)
                        .orElseThrow(() -> new InscripcionException("El taller elegido no es válido."));
                String documentoLimpio = documento == null ? "" : documento.strip();
                long vigentes = inscripciones.countByTallerAndEstado(taller, EstadoInscripcion.VIGENTE);
                boolean duplicado = !documentoLimpio.isEmpty() && inscripciones
                        .existsByTallerAndDocumentoAndEstado(taller, documentoLimpio, EstadoInscripcion.VIGENTE);
                inscripciones.save(taller.inscribir(nombre, documentoLimpio, vigentes, duplicado));
            });
        } catch (OptimisticLockingFailureException ex) {
            // UC-002 A4: el taller cambió durante la confirmación y la inscripción no quedó hecha.
            throw new ConflictoDeConcurrenciaException(
                    "El taller cambió y la inscripción no quedó hecha.", ex);
        }
    }
}
