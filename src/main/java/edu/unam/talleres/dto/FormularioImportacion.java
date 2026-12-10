package edu.unam.talleres.dto;

import java.util.List;

public record FormularioImportacion(List<TallerOpcion> talleres, String tallerId, String error,
        String mensaje, ResultadoImportacion resultado) {
}
