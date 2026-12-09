package edu.unam.talleres.modelo;

import java.time.LocalDate;
import java.lang.reflect.Field;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class InscripcionTest {

    private Taller taller;

    private Participante participante;

    @BeforeEach
    void prepararTaller() {
        LocalDate fechaActual = LocalDate.of(2026, 12, 1);

        taller = new Taller(
            "Programación",
            fechaActual.plusDays(20),
            fechaActual.plusDays(10),
            10,
            fechaActual);
        participante = new Participante("Juan Perez", "12345678");
    }

    // UC-002 BR-001 y BR-004
    @Test
    void debeCrearInscripcionVigente() throws ReflectiveOperationException {
        Inscripcion inscripcion = new Inscripcion(taller, participante);

        assertSame(taller, inscripcion.getTaller());
        assertSame(participante, inscripcion.getParticipante());
        assertEquals("Juan Perez", inscripcion.getParticipante().getNombre());
        assertEquals("12345678", inscripcion.getParticipante().getDocumento());
        assertEquals(EstadoInscripcion.VIGENTE, obtenerEstado(inscripcion));
    }

    @Test
    void debeEliminarEspaciosDeLosDatos() {
        Participante participante = new Participante("  Juan Perez  ", "  12345678  ");

        assertEquals("Juan Perez", participante.getNombre());
        assertEquals("12345678", participante.getDocumento());
    }

    // UC-002 BR-001
    @Test
    void debeRechazarTallerNulo() {
        InscripcionException excepcion = assertThrows(
                InscripcionException.class,
                () -> new Inscripcion(null, participante));

        assertEquals("El taller es obligatorio.", excepcion.getMessage());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   "})
    void debeRechazarNombreInvalido(String nombre) {
        InscripcionException excepcion = assertThrows(
                InscripcionException.class,
                () -> new Participante(nombre, "12345678"));

        assertEquals("El nombre es obligatorio.", excepcion.getMessage());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "   "})
    void debeRechazarDocumentoInvalido(String documento) {
        InscripcionException excepcion = assertThrows(
                InscripcionException.class,
                () -> new Participante("Juan Perez", documento));

        assertEquals("El documento es obligatorio.", excepcion.getMessage());
    }

    // UC-003 BR-001 y BR-002
    @Test
    void debeCancelarInscripcionVigente() throws ReflectiveOperationException {
        Inscripcion inscripcion = new Inscripcion(taller, participante);

        inscripcion.cancelar();

        assertEquals(EstadoInscripcion.CANCELADA, obtenerEstado(inscripcion));
        assertSame(taller, inscripcion.getTaller());
        assertEquals("Juan Perez", inscripcion.getParticipante().getNombre());
        assertEquals("12345678", inscripcion.getParticipante().getDocumento());
    }

    // UC-003 BR-001
    @Test
    void debeRechazarUnaSegundaCancelacion()
            throws ReflectiveOperationException {

        Inscripcion inscripcion = new Inscripcion(taller, participante);

        inscripcion.cancelar();

        InscripcionException excepcion = assertThrows(
                InscripcionException.class,
                inscripcion::cancelar);

        assertEquals("La inscripción ya no está vigente.",
                excepcion.getMessage());

        assertEquals(EstadoInscripcion.CANCELADA, obtenerEstado(inscripcion));
    }

    private EstadoInscripcion obtenerEstado(Inscripcion inscripcion)
            throws ReflectiveOperationException {

        Field campo = Inscripcion.class.getDeclaredField("estado");
        campo.setAccessible(true);
        return (EstadoInscripcion) campo.get(inscripcion);
    }
}