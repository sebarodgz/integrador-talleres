package edu.unam.talleres.servicio;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import edu.unam.talleres.dto.TallerEditable;
import edu.unam.talleres.modelo.ConflictoDeConcurrenciaException;
import edu.unam.talleres.modelo.EstadoInscripcion;
import edu.unam.talleres.modelo.Taller;
import edu.unam.talleres.modelo.TallerException;
import edu.unam.talleres.repositorio.InscripcionRepository;
import edu.unam.talleres.repositorio.TallerRepository;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class TallerService {

    private final TallerRepository talleres;

    private final InscripcionRepository inscripciones;

    private final Clock clock;

    private final TransactionTemplate transactionTemplate;

    public TallerService(TallerRepository talleres, InscripcionRepository inscripciones, Clock clock,
            TransactionTemplate transactionTemplate) {
        this.talleres = talleres;
        this.inscripciones = inscripciones;
        this.clock = clock;
        this.transactionTemplate = transactionTemplate;
    }

    @Transactional
    public void darDeAlta(String nombre, LocalDate fecha, LocalDate fechaLimiteInscripcion, int cupo) {
        // ADR-009: la fecha actual sale del reloj inyectado de la aplicación.
        talleres.save(new Taller(nombre, fecha, fechaLimiteInscripcion, cupo, LocalDate.now(clock)));
    }

    @Transactional(readOnly = true)
    public List<TallerEditable> talleres() {
        // UC-006 paso 2: se muestran los talleres con su cupo y la cantidad de inscriptos
        // vigentes.
        return talleres.findAllByOrderByIdAsc().stream()
                .map(taller -> new TallerEditable(taller.getId(), taller.getNombre(), taller.getFecha(),
                        taller.getFechaLimiteInscripcion(), taller.getCupo(),
                        inscripciones.countByTallerAndEstado(taller, EstadoInscripcion.VIGENTE),
                        taller.getVersion()))
                .toList();
    }

    public void editar(Long tallerId, long version, String nombre, LocalDate fecha,
            LocalDate fechaLimiteInscripcion, int cupo) {
        // ADR-009: la fecha actual sale del reloj inyectado de la aplicación.
        LocalDate hoy = LocalDate.now(clock);
        try {
            transactionTemplate.executeWithoutResult(status -> {
                Taller taller = tallerId == null ? null : talleres.findById(tallerId).orElse(null);
                if (taller == null) {
                    throw new TallerException("El taller elegido no es válido.");
                }
                // UC-006 A4: la edición se rechaza si el taller cambió desde su elección.
                if (taller.getVersion() != version) {
                    throw new ConflictoDeConcurrenciaException(
                            "El taller cambió y la edición no quedó hecha. Vuelva a seleccionar el taller.");
                }
                // UC-006 BR-004: la cantidad de inscripciones vigentes se obtiene en el servicio
                // y la regla la decide la entidad.
                long vigentes = inscripciones.countByTallerAndEstado(taller, EstadoInscripcion.VIGENTE);
                taller.editar(nombre, fecha, fechaLimiteInscripcion, cupo, vigentes, hoy);
                talleres.save(taller);
            });
        } catch (OptimisticLockingFailureException ex) {
            // UC-006 A4: el taller cambió durante la confirmación y la edición no quedó hecha.
            throw new ConflictoDeConcurrenciaException(
                    "El taller cambió y la edición no quedó hecha. Vuelva a seleccionar el taller.", ex);
        }
    }
}
