package edu.unam.talleres.controlador;

import java.time.LocalDate;
import java.util.List;

import edu.unam.talleres.UseCase;
import edu.unam.talleres.dto.FormularioConsultaParticipante;
import edu.unam.talleres.dto.InscripcionDelParticipante;
import edu.unam.talleres.modelo.EstadoInscripcion;
import edu.unam.talleres.modelo.Inscripcion;
import edu.unam.talleres.modelo.Participante;
import edu.unam.talleres.modelo.Taller;
import edu.unam.talleres.repositorio.InscripcionRepository;
import edu.unam.talleres.repositorio.ParticipanteRepository;
import edu.unam.talleres.repositorio.TallerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
class UC007ConsultarLosTalleresDeUnParticipanteTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ParticipanteRepository participantes;

    @Autowired
    private TallerRepository talleres;

    @Autowired
    private InscripcionRepository inscripciones;

    @BeforeEach
    void limpiarBase() {
        inscripciones.deleteAll();
        participantes.deleteAll();
        talleres.deleteAll();
    }

    @Test
    @UseCase(id = "UC-007", businessRules = {"BR-002", "BR-003", "BR-004", "BR-006"})
    void muestraElNombreYLasInscripcionesVigentesYCanceladasDelParticipante() throws Exception {
        Participante participante = participante("Juan Perez", "12345678");
        Taller programacion = crearTaller("Programación", LocalDate.of(2026, 12, 20));
        Taller robotica = crearTaller("Robótica", LocalDate.of(2026, 11, 5));
        inscribir(programacion, participante);
        cancelar(robotica, participante);
        // Otro participante con inscripciones no debe aparecer en la consulta.
        Participante otro = participante("Maria Gomez", "87654321");
        inscribir(programacion, otro);

        mockMvc.perform(get("/participantes")
                        .param("consultado", "true")
                        .param("documento", "12345678"))
                .andExpect(status().isOk())
                .andExpect(view().name("participante/talleres"))
                .andExpect(content().string(containsString("Juan Perez")))
                .andExpect(content().string(containsString("Programación")))
                .andExpect(content().string(containsString("20/12/2026")))
                .andExpect(content().string(containsString("Vigente")))
                .andExpect(content().string(containsString("Robótica")))
                .andExpect(content().string(containsString("05/11/2026")))
                .andExpect(content().string(containsString("Cancelada")))
                .andExpect(content().string(not(containsString("Maria Gomez"))))
                .andExpect(resultado -> {
                    FormularioConsultaParticipante formulario = formulario(resultado);
                    assertTrue(formulario.consultado());
                    assertEquals("12345678", formulario.documento());
                    assertNull(formulario.error());
                    assertEquals("Juan Perez", formulario.nombre());
                    List<InscripcionDelParticipante> filas = formulario.inscripciones();
                    assertEquals(2, filas.size());
                    assertEquals("Programación", filas.get(0).taller());
                    assertEquals(LocalDate.of(2026, 12, 20), filas.get(0).fechaInicio());
                    assertEquals("Vigente", filas.get(0).estado());
                    assertEquals("Robótica", filas.get(1).taller());
                    assertEquals(LocalDate.of(2026, 11, 5), filas.get(1).fechaInicio());
                    assertEquals("Cancelada", filas.get(1).estado());
                });

        assertEquals(2, inscripciones.countByTallerAndEstado(programacion,
                EstadoInscripcion.VIGENTE), "La consulta no modifica las inscripciones vigentes");
        assertEquals(1, inscripciones.countByTallerAndEstado(robotica,
                EstadoInscripcion.CANCELADA), "Las canceladas se conservan como constancia");
        assertEquals(3L, inscripciones.count(), "La consulta no crea ni elimina inscripciones");
        assertEquals(2L, talleres.count(), "La consulta no modifica los talleres");
        assertEquals(2L, participantes.count(), "La consulta no modifica los participantes");
    }

    @Test
    @UseCase(id = "UC-007", businessRules = {"BR-002"})
    void avisaCuandoElParticipanteNoRegistraInscripciones() throws Exception {
        participante("Ana Gomez", "87654321");

        mockMvc.perform(get("/participantes")
                        .param("consultado", "true")
                        .param("documento", "87654321"))
                .andExpect(status().isOk())
                .andExpect(view().name("participante/talleres"))
                .andExpect(content().string(containsString("Ana Gomez")))
                .andExpect(content().string(containsString(
                        "El participante no registra inscripciones.")))
                .andExpect(resultado -> {
                    FormularioConsultaParticipante formulario = formulario(resultado);
                    assertTrue(formulario.consultado());
                    assertEquals("87654321", formulario.documento());
                    assertNull(formulario.error());
                    assertEquals("Ana Gomez", formulario.nombre());
                    assertTrue(formulario.inscripciones().isEmpty());
                });

        assertEquals(0L, inscripciones.count(), "La consulta no crea inscripciones");
        assertEquals(1L, participantes.count(), "La consulta no modifica los participantes");
    }

    @Test
    @UseCase(id = "UC-007", businessRules = {"BR-005"})
    void ordenaPorFechaDeInicioDescendenteYPorNombreAnteFechasIguales() throws Exception {
        Participante participante = participante("Juan Perez", "12345678");
        Taller marzo = crearTaller("Zeta", LocalDate.of(2026, 3, 10));
        Taller junioZeta = crearTaller("Beta", LocalDate.of(2026, 6, 15));
        Taller junioAlfa = crearTaller("Alfa", LocalDate.of(2026, 6, 15));
        Taller septiembre = crearTaller("Omega", LocalDate.of(2026, 9, 20));
        inscribir(marzo, participante);
        inscribir(junioZeta, participante);
        inscribir(junioAlfa, participante);
        inscribir(septiembre, participante);

        mockMvc.perform(get("/participantes")
                        .param("consultado", "true")
                        .param("documento", "12345678"))
                .andExpect(status().isOk())
                .andExpect(view().name("participante/talleres"))
                .andExpect(resultado -> {
                    List<InscripcionDelParticipante> filas = formulario(resultado).inscripciones();
                    assertEquals(4, filas.size());
                    assertEquals("Omega", filas.get(0).taller(),
                            "Primero la fecha de inicio más reciente");
                    assertEquals("Alfa", filas.get(1).taller(),
                            "Ante fechas iguales, por nombre del taller");
                    assertEquals("Beta", filas.get(2).taller());
                    assertEquals("Zeta", filas.get(3).taller(),
                            "Última la fecha de inicio más antigua");
                });
    }

    @Test
    @UseCase(id = "UC-007", scenario = "A1: Datos faltantes o inválidos",
            businessRules = {"BR-001"})
    void rechazaElDocumentoFaltanteSinPerderLoIngresado() throws Exception {
        participante("Juan Perez", "12345678");

        mockMvc.perform(get("/participantes")
                        .param("consultado", "true"))
                .andExpect(status().isOk())
                .andExpect(view().name("participante/talleres"))
                .andExpect(content().string(containsString("El documento es obligatorio.")))
                .andExpect(resultado -> {
                    FormularioConsultaParticipante formulario = formulario(resultado);
                    assertFalse(formulario.consultado(), "No se confirma la consulta");
                    assertEquals("", formulario.documento(), "Conserva el documento ingresado");
                    assertEquals("El documento es obligatorio.", formulario.error());
                    assertNull(formulario.nombre());
                    assertTrue(formulario.inscripciones().isEmpty());
                });

        assertEquals(0L, inscripciones.count(), "La consulta inválida no modifica los datos");
        assertEquals(1L, participantes.count(), "La consulta inválida no modifica los datos");
    }

    @Test
    @UseCase(id = "UC-007", scenario = "A1: Datos faltantes o inválidos",
            businessRules = {"BR-001"})
    void rechazaElDocumentoConMasDeNueveCaracteresConservandoLoIngresado() throws Exception {
        participante("Juan Perez", "12345678");

        mockMvc.perform(get("/participantes")
                        .param("consultado", "true")
                        .param("documento", "1234567890"))
                .andExpect(status().isOk())
                .andExpect(view().name("participante/talleres"))
                .andExpect(content().string(containsString(
                        "El documento no puede superar los 9 caracteres.")))
                .andExpect(resultado -> {
                    FormularioConsultaParticipante formulario = formulario(resultado);
                    assertFalse(formulario.consultado(), "No se confirma la consulta");
                    assertEquals("1234567890", formulario.documento(),
                            "Conserva el documento ingresado");
                    assertEquals("El documento no puede superar los 9 caracteres.",
                            formulario.error());
                    assertNull(formulario.nombre());
                    assertTrue(formulario.inscripciones().isEmpty());
                });

        assertEquals(0L, inscripciones.count(), "La consulta inválida no modifica los datos");
        assertEquals(1L, participantes.count(), "La consulta inválida no modifica los datos");
    }

    @Test
    @UseCase(id = "UC-007", scenario = "A2: Participante no registrado",
            businessRules = {"BR-002"})
    void avisaCuandoNoHayUnParticipanteRegistradoConEseDocumento() throws Exception {
        Participante participante = participante("Juan Perez", "12345678");
        Taller taller = crearTaller("Programación", LocalDate.of(2026, 12, 20));
        inscribir(taller, participante);

        mockMvc.perform(get("/participantes")
                        .param("consultado", "true")
                        .param("documento", "99999999"))
                .andExpect(status().isOk())
                .andExpect(view().name("participante/talleres"))
                .andExpect(content().string(containsString(
                        "No hay un participante registrado con ese documento.")))
                .andExpect(content().string(not(containsString("Juan Perez"))))
                .andExpect(resultado -> {
                    FormularioConsultaParticipante formulario = formulario(resultado);
                    assertFalse(formulario.consultado(), "No se confirma la consulta");
                    assertEquals("99999999", formulario.documento(),
                            "Conserva el documento ingresado");
                    assertEquals("No hay un participante registrado con ese documento.",
                            formulario.error());
                    assertNull(formulario.nombre());
                    assertTrue(formulario.inscripciones().isEmpty());
                });

        assertEquals(1L, inscripciones.count(), "La consulta inválida no modifica los datos");
        assertEquals(1L, participantes.count(), "La consulta inválida no modifica los datos");
        assertEquals(1L, talleres.count(), "La consulta inválida no modifica los datos");
    }

    @Test
    @UseCase(id = "UC-007", scenario = "A3: El bedel abandona la consulta")
    void descartaLaConsultaCuandoElBedelAbandonaElFormulario() throws Exception {
        Participante participante = participante("Juan Perez", "12345678");
        Taller taller = crearTaller("Programación", LocalDate.of(2026, 12, 20));
        inscribir(taller, participante);

        mockMvc.perform(get("/participantes"))
                .andExpect(status().isOk())
                .andExpect(view().name("participante/talleres"))
                .andExpect(content().string(containsString(
                        "Consultar los talleres de un participante")))
                .andExpect(content().string(not(containsString("Juan Perez"))))
                .andExpect(resultado -> {
                    FormularioConsultaParticipante formulario = formulario(resultado);
                    assertFalse(formulario.consultado(), "No se confirma la consulta");
                    assertEquals("", formulario.documento());
                    assertNull(formulario.error());
                    assertNull(formulario.nombre(), "No se muestran resultados");
                    assertTrue(formulario.inscripciones().isEmpty(), "No se muestran resultados");
                });

        assertEquals(1L, inscripciones.count(), "La consulta abandonada no modifica los datos");
        assertEquals(1, inscripciones.countByTallerAndEstado(taller, EstadoInscripcion.VIGENTE),
                "La inscripción conserva su estado");
        assertEquals(1L, participantes.count(), "La consulta abandonada no modifica los datos");
    }

    private Taller crearTaller(String nombre, LocalDate fechaInicio) {
        return talleres.save(new Taller(nombre, fechaInicio, fechaInicio.minusDays(10), 50,
                fechaInicio.minusDays(20)));
    }

    private Participante participante(String nombre, String documento) {
        return participantes.save(new Participante(nombre, documento));
    }

    private void inscribir(Taller taller, Participante participante) {
        inscripciones.save(new Inscripcion(taller, participante));
    }

    private void cancelar(Taller taller, Participante participante) {
        Inscripcion cancelada = new Inscripcion(taller, participante);
        cancelada.cancelar();
        inscripciones.save(cancelada);
    }

    private FormularioConsultaParticipante formulario(MvcResult resultado) {
        return (FormularioConsultaParticipante) resultado.getModelAndView()
                .getModel().get("formulario");
    }
}
