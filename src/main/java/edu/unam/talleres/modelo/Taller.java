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

    @Column(name = "inscripciones_cerradas", nullable = false)
    private boolean inscripcionesCerradas;

    @Version
    private long version;

    protected Taller() {
    }

    // UC-001 BR-003: el taller nace con la inscripción abierta.
    public Taller(String nombre, LocalDate fecha, LocalDate fechaLimiteInscripcion, int cupo,
            LocalDate fechaActual) {
        validarDatos(nombre, fecha, fechaLimiteInscripcion, cupo, fechaActual);
        this.nombre = nombre.strip();
        this.fecha = fecha;
        this.fechaLimiteInscripcion = fechaLimiteInscripcion;
        this.cupo = cupo;
    }

    // UC-001 BR-001 / UC-006 BR-001: el nombre, la fecha de inicio, la fecha límite de
    // inscripción y el cupo son obligatorios.
    // UC-001 BR-004 / UC-006 BR-003: la fecha límite de inscripción es estrictamente posterior
    // a la fecha actual y no posterior a la fecha de inicio del taller.
    // UC-001 BR-002 / UC-006 BR-002: el cupo es un entero mayor que cero y menor o igual a cien.
    private static void validarDatos(String nombre, LocalDate fecha, LocalDate fechaLimiteInscripcion,
            int cupo, LocalDate fechaActual) {
        if (nombre == null || nombre.isBlank()) {
            throw new TallerException("El nombre es obligatorio.");
        }
        if (fecha == null) {
            throw new TallerException("La fecha de inicio es obligatoria.");
        }
        if (fechaLimiteInscripcion == null) {
            throw new TallerException("La fecha límite de inscripción es obligatoria.");
        }
        if (!fechaLimiteInscripcion.isAfter(fechaActual) || fechaLimiteInscripcion.isAfter(fecha)) {
            throw new TallerException("La fecha límite de inscripción debe ser posterior a la "
                    + "fecha actual y no posterior a la fecha de inicio del taller.");
        }
        if (cupo < 1 || cupo > 100) {
            throw new TallerException("El cupo debe ser un número entero mayor que cero y menor o igual a cien.");
        }
    }

    // UC-006 BR-004: el nuevo cupo no puede ser inferior a la cantidad de inscripciones
    // vigentes del taller.
    // UC-006 BR-005: la edición no cancela ni modifica las inscripciones existentes.
    // UC-006 BR-006: la edición no reabre las inscripciones cerradas manualmente.
    public void editar(String nombre, LocalDate fecha, LocalDate fechaLimiteInscripcion, int cupo,
            long vigentes, LocalDate fechaActual) {
        validarDatos(nombre, fecha, fechaLimiteInscripcion, cupo, fechaActual);
        if (cupo < vigentes) {
            throw new TallerException(
                    "El nuevo cupo no puede ser inferior a la cantidad de inscriptos vigentes del taller.");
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

    public LocalDate getFecha() {
        return fecha;
    }

    public LocalDate getFechaLimiteInscripcion() {
        return fechaLimiteInscripcion;
    }

    public int getCupo() {
        return cupo;
    }

    public long getVersion() {
        return version;
    }

    // UC-002 BR-005: el taller se ofrece solo hasta la fecha límite de inscripción inclusive.
    // UC-005 BR-002: cerradas las inscripciones, no se admiten nuevas aunque el plazo siga vigente.
    public boolean inscripcionAbierta(LocalDate fechaActual) {
        return !this.inscripcionesCerradas && !fechaActual.isAfter(this.fechaLimiteInscripcion);
    }

    // UC-005 BR-004: solo se cierra un taller con la inscripción abierta y la fecha actual
    // estrictamente anterior a la fecha límite de inscripción.
    public boolean puedeCerrarInscripcionesManualmente(LocalDate fechaActual) {
        return !this.inscripcionesCerradas && fechaActual.isBefore(this.fechaLimiteInscripcion);
    }

    // UC-005 BR-001: el bedel puede cerrar manualmente antes de la fecha límite.
    // UC-005 BR-003: el cierre no cancela ni modifica las inscripciones existentes.
    public void cerrarInscripciones(LocalDate fechaActual) {
        if (!puedeCerrarInscripcionesManualmente(fechaActual)) {
            throw new TallerException("El taller ya fue cerrado o alcanzó su fecha límite de "
                    + "inscripción y no puede cerrarse manualmente.");
        }
        this.inscripcionesCerradas = true;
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
