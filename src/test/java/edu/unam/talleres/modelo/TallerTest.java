package edu.unam.talleres.modelo;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class TallerTest {

    private static final LocalDate FECHA_ACTUAL = LocalDate.of(2026, 12, 1);
    private static final LocalDate FECHA_LIMITE = LocalDate.of(2026, 12, 10);
    private static final LocalDate FECHA_INICIO = LocalDate.of(2026, 12, 20);

    // UC-001 BR-001 y BR-002
    @ParameterizedTest
    @ValueSource(ints = {1, 50, 100})
    void debeCrearTallerConDatosValidos(int cupo) {
        Taller taller = new Taller(
                "Programación", FECHA_INICIO, FECHA_LIMITE, cupo, FECHA_ACTUAL);

        assertEquals("Programación", taller.getNombre());
    }

    @Test
    void debeEliminarEspaciosDelNombre() {
        Taller taller = new Taller(
                "  Programación  ", FECHA_INICIO, FECHA_LIMITE, 20, FECHA_ACTUAL);

        assertEquals("Programación", taller.getNombre());
    }

    // UC-001 BR-001
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   "})
    void debeRechazarNombreInvalido(String nombre) {
        TallerException excepcion = assertThrows(
                TallerException.class,
                () -> new Taller(nombre, FECHA_INICIO, FECHA_LIMITE,
                        20, FECHA_ACTUAL));

        assertEquals("El nombre es obligatorio.", excepcion.getMessage());
    }

    @Test
    void debeRechazarFechaNula() {
        TallerException excepcion = assertThrows(
                TallerException.class,
                () -> new Taller("Programación", null, FECHA_LIMITE,
                        20, FECHA_ACTUAL));

        assertEquals("La fecha de inicio es obligatoria.", excepcion.getMessage());
    }

    @Test
    void debeRechazarFechaLimiteNula() {
        TallerException excepcion = assertThrows(
                TallerException.class,
                () -> new Taller("Programación", FECHA_INICIO, null,
                        20, FECHA_ACTUAL));

        assertEquals("La fecha límite de inscripción es obligatoria.",
                excepcion.getMessage());
    }

    // UC-001 BR-004
    @ParameterizedTest
    @ValueSource(ints = {-1, 0})
    void debeRechazarFechaNoFutura(int dias) {
        LocalDate fecha = FECHA_ACTUAL.plusDays(dias);

        assertThrows(TallerException.class,
                () -> new Taller("Programación", fecha, fecha,
                        20, FECHA_ACTUAL));
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0})
    void debeRechazarFechaLimiteNoPosteriorAlAlta(int dias) {
        assertThrows(TallerException.class,
                () -> new Taller("Programación", FECHA_INICIO,
                        FECHA_ACTUAL.plusDays(dias), 20, FECHA_ACTUAL));
    }

    @Test
    void debeRechazarFechaLimitePosteriorAlInicio() {
        assertThrows(TallerException.class,
                () -> new Taller("Programación", FECHA_INICIO,
                        FECHA_INICIO.plusDays(1), 20, FECHA_ACTUAL));
    }

    @Test
    void debePermitirFechaLimiteIgualAlInicio() {
        assertDoesNotThrow(
                () -> new Taller("Programación", FECHA_INICIO,
                        FECHA_INICIO, 20, FECHA_ACTUAL));
    }

    // UC-001 BR-002
    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 101})
    void debeRechazarCupoInvalido(int cupo) {
        assertThrows(TallerException.class,
                () -> new Taller("Programación", FECHA_INICIO,
                        FECHA_LIMITE, cupo, FECHA_ACTUAL));
    }

    // UC-001 BR-003 y UC-002 BR-002
    @ParameterizedTest
    @ValueSource(longs = {0, 9})
    void debePermitirInscripcionConCupoDisponible(long vigentes) {
        Taller taller = crearTaller();

        Inscripcion inscripcion = taller.inscribir(
                new Participante("Juan Perez", "12345678"), vigentes, false, FECHA_ACTUAL);

        assertNotNull(inscripcion);
        assertSame(taller, inscripcion.getTaller());
        assertEquals("Juan Perez", inscripcion.getParticipante().getNombre());
        assertEquals("12345678", inscripcion.getParticipante().getDocumento());
    }

    // UC-002 BR-002
    @ParameterizedTest
    @ValueSource(longs = {10, 11})
    void debeRechazarInscripcionSinCupo(long vigentes) {
        Taller taller = crearTaller();

        InscripcionException excepcion = assertThrows(
                InscripcionException.class,
                () -> taller.inscribir(new Participante("Juan Perez", "12345678"),
                        vigentes, false, FECHA_ACTUAL));

        assertEquals("El taller ya no tiene lugar.", excepcion.getMessage());
    }

    // UC-002 BR-003
    @Test
    void debeRechazarInscripcionDuplicada() {
        Taller taller = crearTaller();

        InscripcionException excepcion = assertThrows(
                InscripcionException.class,
                () -> taller.inscribir(new Participante("Juan Perez", "12345678"),
                        1, true, FECHA_ACTUAL));

        assertEquals("La persona ya está inscripta en el taller.",
                excepcion.getMessage());
    }

    // UC-002 BR-001
    @Test
    void debeRechazarInscripcionConNombreInvalido() {
        Taller taller = crearTaller();

        assertThrows(InscripcionException.class,
                () -> new Participante("", "12345678"));
    }

    @Test
    void debeRechazarInscripcionConDocumentoInvalido() {
        Taller taller = crearTaller();

        assertThrows(InscripcionException.class,
                () -> new Participante("Juan Perez", ""));
    }

    // UC-002 BR-005
    @ParameterizedTest
    @ValueSource(ints = {-1, 0})
    void debePermitirInscripcionHastaFechaLimiteInclusive(int dias) {
        Taller taller = crearTaller();
        LocalDate fecha = FECHA_LIMITE.plusDays(dias);

        assertTrue(taller.inscripcionAbierta(fecha));

        Inscripcion inscripcion = taller.inscribir(
                new Participante("Juan Perez", "12345678"), 0, false, fecha);

        assertNotNull(inscripcion);
    }

    @Test
    void debeRechazarInscripcionDespuesDeFechaLimite() {
        Taller taller = crearTaller();
        LocalDate fecha = FECHA_LIMITE.plusDays(1);

        assertFalse(taller.inscripcionAbierta(fecha));

        InscripcionException excepcion = assertThrows(
                InscripcionException.class,
                () -> taller.inscribir(new Participante("Juan Perez", "12345678"),
                        0, false, fecha));

        assertEquals("La inscripción del taller ya está cerrada.",
                excepcion.getMessage());
    }


    // UC-006 BR-001, BR-002 y BR-003
    @Test
    void debeEditarTallerConDatosValidos() {
        Taller taller = crearTaller();

        LocalDate nuevaFecha = FECHA_INICIO.plusDays(5);
        LocalDate nuevaFechaLimite = FECHA_LIMITE.plusDays(5);

        taller.editar("  Programación Avanzada  ",
                nuevaFecha, nuevaFechaLimite, 20, 5, FECHA_ACTUAL);

        assertEquals("Programación Avanzada", taller.getNombre());
        assertEquals(nuevaFecha, taller.getFecha());
        assertEquals(nuevaFechaLimite,
                taller.getFechaLimiteInscripcion());
        assertEquals(20, taller.getCupo());
    }

    // UC-006 BR-001
    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   "})
    void debeRechazarEdicionConNombreInvalido(String nombre) {
        Taller taller = crearTaller();

        assertThrows(TallerException.class,
                () -> taller.editar(nombre, FECHA_INICIO,
                        FECHA_LIMITE, 10, 0, FECHA_ACTUAL));

        assertEquals("Programación", taller.getNombre());
    }

    // UC-006 BR-001
    @Test
    void debeRechazarEdicionConFechasNulas() {
        Taller taller = crearTaller();

        assertThrows(TallerException.class,
                () -> taller.editar("Programación", null,
                        FECHA_LIMITE, 10, 0, FECHA_ACTUAL));

        assertThrows(TallerException.class,
                () -> taller.editar("Programación", FECHA_INICIO,
                        null, 10, 0, FECHA_ACTUAL));
    }

    // UC-006 BR-002
    @ParameterizedTest
    @ValueSource(ints = {1, 100})
    void debePermitirEditarCupoEnLosLimites(int cupo) {
        Taller taller = crearTaller();

        taller.editar("Programación", FECHA_INICIO,
                FECHA_LIMITE, cupo, 0, FECHA_ACTUAL);

        assertEquals(cupo, taller.getCupo());
    }

    // UC-006 BR-002
    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 101})
    void debeRechazarEdicionConCupoInvalido(int cupo) {
        Taller taller = crearTaller();

        assertThrows(TallerException.class,
                () -> taller.editar("Programación", FECHA_INICIO,
                        FECHA_LIMITE, cupo, 0, FECHA_ACTUAL));

        assertEquals(10, taller.getCupo());
    }

    // UC-006 BR-003
    @ParameterizedTest
    @ValueSource(ints = {-1, 0})
    void debeRechazarEdicionConFechaLimiteNoFutura(int dias) {
        Taller taller = crearTaller();

        assertThrows(TallerException.class,
                () -> taller.editar("Programación", FECHA_INICIO,
                        FECHA_ACTUAL.plusDays(dias),
                        10, 0, FECHA_ACTUAL));

        assertEquals(FECHA_LIMITE,
                taller.getFechaLimiteInscripcion());
    }

    // UC-006 BR-003
    @Test
    void debeRechazarEdicionConFechaLimitePosteriorAlInicio() {
        Taller taller = crearTaller();

        assertThrows(TallerException.class,
                () -> taller.editar("Programación", FECHA_INICIO,
                        FECHA_INICIO.plusDays(1),
                        10, 0, FECHA_ACTUAL));
    }

    // UC-006 BR-003
    @Test
    void debePermitirEditarFechaLimiteIgualAlInicio() {
        Taller taller = crearTaller();

        taller.editar("Programación", FECHA_INICIO,
                FECHA_INICIO, 10, 0, FECHA_ACTUAL);

        assertEquals(FECHA_INICIO,
                taller.getFechaLimiteInscripcion());
    }

    // UC-006 BR-004
    @Test
    void debePermitirEditarCupoIgualALosInscriptosVigentes() {
        Taller taller = crearTaller();

        taller.editar("Programación", FECHA_INICIO,
                FECHA_LIMITE, 5, 5, FECHA_ACTUAL);

        assertEquals(5, taller.getCupo());
    }

    // UC-006 BR-004
    @Test
    void debeRechazarEdicionConCupoMenorALosInscriptos() {
        Taller taller = crearTaller();

        TallerException excepcion = assertThrows(
                TallerException.class,
                () -> taller.editar("Programación Avanzada",
                        FECHA_INICIO.plusDays(5),
                        FECHA_LIMITE.plusDays(5),
                        4, 5, FECHA_ACTUAL));

        assertEquals(
                "El nuevo cupo no puede ser inferior a la cantidad de inscriptos vigentes del taller.",
                excepcion.getMessage());

        // Ningún atributo debe cambiar si la edición falla.
        assertEquals("Programación", taller.getNombre());
        assertEquals(FECHA_INICIO, taller.getFecha());
        assertEquals(FECHA_LIMITE,
                taller.getFechaLimiteInscripcion());
        assertEquals(10, taller.getCupo());
    }


    private Taller crearTaller() {
        return new Taller("Programación", FECHA_INICIO,
                FECHA_LIMITE, 10, FECHA_ACTUAL);
    }
}