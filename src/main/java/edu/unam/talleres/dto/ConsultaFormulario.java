package edu.unam.talleres.dto;

import java.util.List;

public record ConsultaFormulario(List<TallerOpcion> talleres, String tallerId, String desde, String hasta,
        boolean consultado, String mensaje, List<InscriptoOpcion> inscriptos, int pagina, int totalPaginas,
        long totalInscriptos) {
}
