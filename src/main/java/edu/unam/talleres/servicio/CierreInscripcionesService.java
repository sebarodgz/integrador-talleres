package edu.unam.talleres.servicio;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import edu.unam.talleres.dto.TallerOpcion;
import edu.unam.talleres.modelo.ConflictoDeConcurrenciaException;
import edu.unam.talleres.modelo.Taller;
import edu.unam.talleres.modelo.TallerException;
import edu.unam.talleres.repositorio.TallerRepository;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class CierreInscripcionesService {

    private final TallerRepository talleres;

    private final Clock clock;

    private final TransactionTemplate transactionTemplate;

    public CierreInscripcionesService(TallerRepository talleres, Clock clock,
            TransactionTemplate transactionTemplate) {
        this.talleres = talleres;
        this.clock = clock;
        this.transactionTemplate = transactionTemplate;
    }

    @Transactional(readOnly = true)
    public List<TallerOpcion> talleres() {
        // ADR-009: la fecha actual sale del reloj inyectado de la aplicación.
        LocalDate hoy = LocalDate.now(clock);
        // UC-005 A1: solo se ofrecen los talleres cuyas inscripciones puedan cerrarse.
        return talleres.findAllByOrderByIdAsc().stream()
                .filter(taller -> taller.puedeCerrarInscripcionesManualmente(hoy))
                .map(taller -> new TallerOpcion(taller.getId(), taller.getNombre()))
                .toList();
    }

    public void cerrar(Long tallerId) {
        // ADR-009: la fecha actual sale del reloj inyectado de la aplicación.
        LocalDate hoy = LocalDate.now(clock);
        try {
            transactionTemplate.executeWithoutResult(status -> {
                Taller taller = tallerId == null ? null
                        : talleres.buscarParaInscribir(tallerId).orElse(null);
                // UC-005 A2: el taller ya fue cerrado o alcanzó su fecha límite de inscripción.
                if (taller == null) {
                    throw new TallerException("El taller ya fue cerrado o alcanzó su fecha límite "
                            + "de inscripción y no puede cerrarse manualmente.");
                }
                taller.cerrarInscripciones(hoy);
                talleres.save(taller);
            });
        } catch (OptimisticLockingFailureException ex) {
            // UC-005 A3: el taller cambió y el cierre no quedó hecho.
            throw new ConflictoDeConcurrenciaException("El taller cambió y el cierre no quedó hecho.", ex);
        }
    }
}
