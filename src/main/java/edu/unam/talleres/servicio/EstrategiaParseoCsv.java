package edu.unam.talleres.servicio;

import java.util.List;

import edu.unam.talleres.dto.DatosParticipanteCsv;

public interface EstrategiaParseoCsv {

    boolean soporta(List<String> encabezados);

    DatosParticipanteCsv extraer(List<String> encabezados, List<String> fila);
}
