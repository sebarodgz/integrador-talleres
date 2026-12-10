package edu.unam.talleres.dto;

import java.util.List;

public record ResultadoImportacion(int inscriptos, List<FilaRechazada> rechazadas) {
}
