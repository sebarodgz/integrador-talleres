package edu.unam.talleres.modelo;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class TallerTest {

    // UC-001 BR-001 y BR-002
    @ParameterizedTest
    @ValueSource(ints = {1, 50, 100})
    void debeCrearTallerConDatosValidos(int cupo) {
        Taller taller = new Taller(
                "Programación", LocalDate.now().plusDays(1), cupo);

        assertEquals("Programación", taller.getNombre());
    }

    @Test
    void debeEliminarEspaciosDelNombre() {
        Taller taller = new Taller(
                "  Programación  ", LocalDate.now().plusDays(1), 20);

        assertEquals("Programación", taller.getNombre());
    }

    // UC-001 BR-001
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   "})
    void debeRechazarNombreInvalido(String nombre) {
        TallerException excepcion = assertThrows(
                TallerException.class,
                () -> new Taller(nombre, LocalDate.now().plusDays(1), 20));

        assertEquals("El nombre es obligatorio.", excepcion.getMessage());
    }

    @Test
    void debeRechazarFechaNula() {
        TallerException excepcion = assertThrows(
                TallerException.class,
                () -> new Taller("Programación", null, 20));

        assertEquals("La fecha es obligatoria.", excepcion.getMessage());
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0})
    void debeRechazarFechaNoFutura(int dias) {
        TallerException excepcion = assertThrows(
                TallerException.class,
                () -> new Taller("Programación",
                        LocalDate.now().plusDays(dias), 20));

        assertEquals("La fecha debe ser posterior a la fecha actual.",
                excepcion.getMessage());
    }

    // UC-001 BR-002
    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 101})
    void debeRechazarCupoInvalido(int cupo) {
        assertThrows(TallerException.class,
                () -> new Taller("Programación",
                        LocalDate.now().plusDays(1), cupo));
    }

    // UC-001 BR-003 y UC-002 BR-002
    @ParameterizedTest
    @ValueSource(longs = {0, 9})
    void debePermitirInscripcionConCupoDisponible(long vigentes) {
        Taller taller = crearTaller();

        Inscripcion inscripcion = taller.inscribir(
                "Juan Perez", "12345678", vigentes, false);

        assertNotNull(inscripcion);
        assertSame(taller, inscripcion.getTaller());
        assertEquals("Juan Perez", inscripcion.getNombre());
        assertEquals("12345678", inscripcion.getDocumento());
    }

    // UC-002 BR-002
    @ParameterizedTest
    @ValueSource(longs = {10, 11})
    void debeRechazarInscripcionSinCupo(long vigentes) {
        Taller taller = crearTaller();

        InscripcionException excepcion = assertThrows(
                InscripcionException.class,
                () -> taller.inscribir(
                        "Juan Perez", "12345678", vigentes, false));

        assertEquals("El taller ya no tiene lugar.",
                excepcion.getMessage());
    }

    // UC-002 BR-003
    @Test
    void debeRechazarInscripcionDuplicada() {
        Taller taller = crearTaller();

        InscripcionException excepcion = assertThrows(
                InscripcionException.class,
                () -> taller.inscribir(
                        "Juan Perez", "12345678", 1, true));

        assertEquals("La persona ya está inscripta en el taller.",
                excepcion.getMessage());
    }

    // UC-002 BR-001
    @Test
    void debeRechazarInscripcionConNombreInvalido() {
        Taller taller = crearTaller();

        assertThrows(InscripcionException.class,
                () -> taller.inscribir("", "12345678", 0, false));
    }

    @Test
    void debeRechazarInscripcionConDocumentoInvalido() {
        Taller taller = crearTaller();

        assertThrows(InscripcionException.class,
                () -> taller.inscribir("Juan Perez", "", 0, false));
    }

    private Taller crearTaller() {
        return new Taller(
                "Programación", LocalDate.now().plusDays(1), 10);
    }
}