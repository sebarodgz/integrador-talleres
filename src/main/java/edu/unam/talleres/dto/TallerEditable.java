package edu.unam.talleres.dto;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

public record TallerEditable(Long id, String nombre, LocalDate fecha, LocalDate fechaLimiteInscripcion,
        int cupo, long vigentes, long version) {

    private static final DateTimeFormatter FORMATO = DateTimeFormatter.ofPattern("dd/MM/uuuu");

    public String fechaTexto() {
        return fecha.format(FORMATO);
    }

    public String fechaLimiteTexto() {
        return fechaLimiteInscripcion.format(FORMATO);
    }
}
