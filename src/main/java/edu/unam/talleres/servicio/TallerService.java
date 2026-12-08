package edu.unam.talleres.servicio;

import java.time.Clock;
import java.time.LocalDate;

import edu.unam.talleres.modelo.Taller;
import edu.unam.talleres.repositorio.TallerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TallerService {

    private final TallerRepository talleres;

    private final Clock clock;

    public TallerService(TallerRepository talleres, Clock clock) {
        this.talleres = talleres;
        this.clock = clock;
    }

    @Transactional
    public void darDeAlta(String nombre, LocalDate fecha, LocalDate fechaLimiteInscripcion, int cupo) {
        // ADR-009: la fecha actual sale del reloj inyectado de la aplicación.
        talleres.save(new Taller(nombre, fecha, fechaLimiteInscripcion, cupo, LocalDate.now(clock)));
    }
}
