package edu.unam.talleres.modelo;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.SequenceGenerator;

@Entity
public class Participante {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "participante_seq")
    @SequenceGenerator(name = "participante_seq", sequenceName = "participante_seq", allocationSize = 1)
    private Long id;

    @Column(length = 100, nullable = false)
    private String nombre;

    @Column(length = 9, nullable = false, unique = true)
    private String documento;

    protected Participante() {
    }

    // UC-002 BR-001: el nombre y el documento son obligatorios; el nombre admite
    // hasta 100 caracteres y el documento hasta 9.
    public Participante(String nombre, String documento) {
        validarNombre(nombre);
        validarDocumento(documento);
        this.nombre = nombre.strip();
        this.documento = documento.strip();
    }

    public Long getId() {
        return id;
    }

    public String getNombre() {
        return nombre;
    }

    public String getDocumento() {
        return documento;
    }

    // UC-002 BR-006: si el participante ya existe se reutiliza la entidad y se
    // actualiza su nombre si difiere del registrado.
    public void actualizarNombre(String nombre) {
        validarNombre(nombre);
        String nombreLimpio = nombre.strip();
        if (!this.nombre.equals(nombreLimpio)) {
            this.nombre = nombreLimpio;
        }
    }

    private static void validarNombre(String nombre) {
        // UC-002 BR-001: el nombre es obligatorio y admite hasta 100 caracteres.
        if (nombre == null || nombre.isBlank()) {
            throw new InscripcionException("El nombre es obligatorio.");
        }
        if (nombre.strip().length() > 100) {
            throw new InscripcionException("El nombre no puede superar los 100 caracteres.");
        }
    }

    private static void validarDocumento(String documento) {
        // UC-002 BR-001: el documento es obligatorio y admite hasta 9 caracteres.
        if (documento == null || documento.isBlank()) {
            throw new InscripcionException("El documento es obligatorio.");
        }
        if (documento.strip().length() > 9) {
            throw new InscripcionException("El documento no puede superar los 9 caracteres.");
        }
    }
}
