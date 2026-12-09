package edu.unam.talleres.dto;

import java.util.List;

public record FormularioConsultaParticipante(String documento, boolean consultado, String error,
        String nombre, List<InscripcionDelParticipante> inscripciones) {
}
