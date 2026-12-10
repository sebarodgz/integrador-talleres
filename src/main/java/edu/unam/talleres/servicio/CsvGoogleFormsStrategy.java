package edu.unam.talleres.servicio;

import java.util.List;

import edu.unam.talleres.dto.DatosParticipanteCsv;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(1)
public class CsvGoogleFormsStrategy implements EstrategiaParseoCsv {

    // UC-008 BR-002: reconoce las exportaciones de Google Forms con Marca temporal o
    // Timestamp junto con columnas de nombre y documento, ignorando las demás columnas.
    @Override
    public boolean soporta(List<String> encabezados) {
        return EncabezadosCsv.tieneMarcaTemporal(encabezados)
                && EncabezadosCsv.indiceNombre(encabezados) >= 0
                && EncabezadosCsv.indiceDocumento(encabezados) >= 0;
    }

    @Override
    public DatosParticipanteCsv extraer(List<String> encabezados, List<String> fila) {
        return new DatosParticipanteCsv(
                EncabezadosCsv.valor(fila, EncabezadosCsv.indiceNombre(encabezados)),
                EncabezadosCsv.valor(fila, EncabezadosCsv.indiceDocumento(encabezados)));
    }
}
