package edu.unam.talleres.dto;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

public record InscripcionDelParticipante(String taller, LocalDate fechaInicio, String estado) {

    private static final DateTimeFormatter FORMATO = DateTimeFormatter.ofPattern("dd/MM/uuuu");

    public String fechaInicioTexto() {
        return fechaInicio.format(FORMATO);
    }
}
