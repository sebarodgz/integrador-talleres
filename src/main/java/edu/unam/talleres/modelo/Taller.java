package edu.unam.talleres.modelo;

import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Version;

@Entity
public class Taller {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "taller_seq")
    @SequenceGenerator(name = "taller_seq", sequenceName = "taller_seq", allocationSize = 1)
    private Long id;

    @Column(length = 100, nullable = false)
    private String nombre;

    private LocalDate fecha;

    @Column(name = "fecha_limite_inscripcion", nullable = false)
    private LocalDate fechaLimiteInscripcion;

    private int cupo;

    @Version
    private long version;

    protected Taller() {
    }

    // UC-001 BR-003: el taller nace abierto; no existe otro estado.
    public Taller(String nombre, LocalDate fecha, LocalDate fechaLimiteInscripcion, int cupo,
            LocalDate fechaActual) {
        // UC-001 BR-001: el nombre, la fecha, la fecha límite de inscripción y el cupo
        // son obligatorios.
        if (nombre == null || nombre.isBlank()) {
            throw new TallerException("El nombre es obligatorio.");
        }
        if (fecha == null) {
            throw new TallerException("La fecha de inicio es obligatoria.");
        }
        if (fechaLimiteInscripcion == null) {
            throw new TallerException("La fecha límite de inscripción es obligatoria.");
        }
        // UC-001 BR-004: la fecha límite es estrictamente posterior a la fecha actual
        // y no posterior a la fecha de inicio del taller.
        if (!fechaLimiteInscripcion.isAfter(fechaActual) || fechaLimiteInscripcion.isAfter(fecha)) {
            throw new TallerException("La fecha límite de inscripción debe ser posterior a la "
                    + "fecha actual y no posterior a la fecha de inicio del taller.");
        }
        // UC-001 BR-002: el cupo es un entero mayor que cero y menor o igual a cien.
        if (cupo < 1 || cupo > 100) {
            throw new TallerException("El cupo debe ser un número entero mayor que cero y menor o igual a cien.");
        }
        this.nombre = nombre.strip();
        this.fecha = fecha;
        this.fechaLimiteInscripcion = fechaLimiteInscripcion;
        this.cupo = cupo;
    }

    public Long getId() {
        return id;
    }

    public String getNombre() {
        return nombre;
    }

    // UC-002 BR-005: el taller se ofrece solo hasta la fecha límite de inscripción inclusive.
    public boolean inscripcionAbierta(LocalDate fechaActual) {
        return !fechaActual.isAfter(this.fechaLimiteInscripcion);
    }

    public Inscripcion inscribir(String nombre, String documento, long vigentes, boolean duplicado,
            LocalDate fechaActual) {
        // UC-002 BR-005: solo se aceptan inscripciones hasta la fecha límite inclusive.
        if (!inscripcionAbierta(fechaActual)) {
            throw new InscripcionException("La inscripción del taller ya está cerrada.");
        }
        // UC-002 BR-003: la misma persona no queda dos veces vigente en el mismo taller.
        if (duplicado) {
            throw new InscripcionException("La persona ya está inscripta en el taller.");
        }
        // UC-002 BR-002: no se inscribe si las inscripciones vigentes ya cubren el cupo.
        if (vigentes >= this.cupo) {
            throw new InscripcionException("El taller ya no tiene lugar.");
        }
        return new Inscripcion(this, nombre, documento);
    }
}
