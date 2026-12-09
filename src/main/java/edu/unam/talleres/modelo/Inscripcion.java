package edu.unam.talleres.modelo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.SequenceGenerator;

@Entity
public class Inscripcion {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "inscripcion_seq")
    @SequenceGenerator(name = "inscripcion_seq", sequenceName = "inscripcion_seq", allocationSize = 1)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "taller_id", nullable = false)
    private Taller taller;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "participante_id", nullable = false)
    private Participante participante;

    @Enumerated(EnumType.STRING)
    @Column(length = 20, nullable = false)
    private EstadoInscripcion estado;

    protected Inscripcion() {
    }

    public Inscripcion(Taller taller, Participante participante) {
        // UC-002 BR-001: el taller y los datos del participante son obligatorios.
        if (taller == null) {
            throw new InscripcionException("El taller es obligatorio.");
        }
        if (participante == null) {
            throw new InscripcionException("El documento es obligatorio.");
        }
        this.taller = taller;
        this.participante = participante;
        // UC-002 BR-004: la inscripción nace vigente.
        this.estado = EstadoInscripcion.VIGENTE;
    }

    public Long getId() {
        return id;
    }

    public Taller getTaller() {
        return taller;
    }

    public Participante getParticipante() {
        return participante;
    }

    public EstadoInscripcion getEstado() {
        return estado;
    }

    public void cancelar() {
        // UC-003 BR-001: solo una inscripción en estado vigente puede pasar a cancelada.
        if (this.estado != EstadoInscripcion.VIGENTE) {
            throw new InscripcionException("La inscripción ya no está vigente.");
        }
        // UC-003 BR-002: la inscripción no se borra, se conserva como constancia sin vigencia.
        this.estado = EstadoInscripcion.CANCELADA;
    }
}
