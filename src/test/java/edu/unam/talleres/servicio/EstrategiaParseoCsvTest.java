package edu.unam.talleres.servicio;

import java.util.Arrays;
import java.util.List;

import edu.unam.talleres.dto.DatosParticipanteCsv;
import org.junit.jupiter.api.Test;
import org.springframework.core.annotation.Order;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EstrategiaParseoCsvTest {

    private final CsvGoogleFormsStrategy googleForms = new CsvGoogleFormsStrategy();
    private final CsvSimpleStrategy simple = new CsvSimpleStrategy();

    @Test
    void debeNormalizarMayusculasTildesComillasBomYEspacios() {
        assertEquals("numero de documento",
                EncabezadosCsv.normalizar("\uFEFF  \"Número   de   Documento\"  "));
        assertEquals("", EncabezadosCsv.normalizar(null));
    }

    @Test
    void debeDevolverVacioCuandoElIndiceEstaFueraDeRangoOElValorEsNulo() {
        List<String> fila = Arrays.asList("  Ana Gomez  ", null);

        assertEquals("Ana Gomez", EncabezadosCsv.valor(fila, 0));
        assertEquals("", EncabezadosCsv.valor(fila, 1));
        assertEquals("", EncabezadosCsv.valor(fila, 5));
        assertEquals("", EncabezadosCsv.valor(fila, -1));
    }

    @Test
    void googleFormsDebeSoportarMarcaTemporalYTimestampConVariantesDeEncabezado() {
        assertTrue(googleForms.soporta(
                List.of("Marca temporal", "Nombre y apellido", "Número de documento", "Correo")));
        assertTrue(googleForms.soporta(
                List.of("\uFEFFTimestamp", "Apellido y Nombre", "DNI")));
    }

    @Test
    void googleFormsNoDebeSoportarCsvSinMarcaTemporalOSinColumnasObligatorias() {
        assertFalse(googleForms.soporta(List.of("nombre", "documento")));
        assertFalse(googleForms.soporta(List.of("Marca temporal", "Nombre", "Correo")));
        assertFalse(googleForms.soporta(List.of("Marca temporal", "DNI", "Correo")));
    }

    @Test
    void googleFormsDebeExtraerIgnorandoColumnasExtraYOrden() {
        List<String> encabezados = List.of(
                "Marca temporal", "Correo", "DNI", "Comentarios", "Nombre completo");
        List<String> fila = List.of(
                "2026-12-10 10:00:00", "juan@unam.edu.ar", " 35123456 ", "ok", "  Juan Pérez  ");

        DatosParticipanteCsv datos = googleForms.extraer(encabezados, fila);

        assertEquals("Juan Pérez", datos.nombre());
        assertEquals("35123456", datos.documento());
    }

    @Test
    void simpleDebeSoportarEncabezadosConVariantesYRechazarSiFaltaAlguno() {
        assertTrue(simple.soporta(List.of("\uFEFF\"Nombre\"", "Documento")));
        assertTrue(simple.soporta(List.of("Nro de documento", "Nombre y apellidos", "Carrera")));
        assertFalse(simple.soporta(List.of("Nombre", "Correo")));
        assertFalse(simple.soporta(List.of("DNI", "Telefono")));
    }

    @Test
    void simpleDebeExtraerConColumnasInvertidasYFilasIncompletas() {
        List<String> encabezados = List.of("Documento", "Nombre");

        DatosParticipanteCsv completo = simple.extraer(encabezados, List.of(" 40111222 ", "  Lucía  "));
        assertEquals("Lucía", completo.nombre());
        assertEquals("40111222", completo.documento());

        DatosParticipanteCsv incompleto = simple.extraer(encabezados, List.of("40111222"));
        assertEquals("", incompleto.nombre());
        assertEquals("40111222", incompleto.documento());
    }

    @Test
    void googleFormsDebeTenerMayorPrioridadQueSimple() {
        Order ordenGoogleForms = CsvGoogleFormsStrategy.class.getAnnotation(Order.class);
        Order ordenSimple = CsvSimpleStrategy.class.getAnnotation(Order.class);

        assertNotNull(ordenGoogleForms);
        assertNotNull(ordenSimple);
        assertTrue(ordenGoogleForms.value() < ordenSimple.value());
    }
}