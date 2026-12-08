package edu.unam.talleres.dto;

import java.util.List;

public record FormularioEdicionTaller(List<TallerEditable> talleres, String tallerId, String version,
        String nombre, String fecha, String fechaLimiteInscripcion, String cupo, String error,
        String mensaje) {

    public boolean seleccionado() {
        return tallerId != null && !tallerId.isBlank();
    }
}
