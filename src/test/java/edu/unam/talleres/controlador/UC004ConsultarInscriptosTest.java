package edu.unam.talleres.controlador;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import edu.unam.talleres.UseCase;
import edu.unam.talleres.dto.ConsultaFormulario;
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
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
class UC004ConsultarInscriptosTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TallerRepository talleres;

    @Autowired
    private InscripcionRepository inscripciones;

    @Autowired
    private ParticipanteRepository participantes;

    @BeforeEach
    void limpiarBase() {
        inscripciones.deleteAll();
        participantes.deleteAll();
        talleres.deleteAll();
    }

    @Test
    @UseCase(id = "UC-004", businessRules = {"BR-001", "BR-002", "BR-003", "BR-004"})
    void muestraLaPrimeraPaginaDeLosInscriptosVigentesDelTaller() throws Exception {
        Taller taller = crearTaller("Programación", LocalDate.of(2026, 12, 20));
        crearInscripto(taller, "Juan Perez", "12345678");
        crearInscripto(taller, "Maria Gomez", "87654321");
        crearCancelado(taller, "Pedro Diaz", "11223344");

        mockMvc.perform(get("/talleres")
                        .param("consultado", "true")
                        .param("tallerId", taller.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(view().name("consultar/inscriptos"))
                .andExpect(content().string(not(containsString("Pedro Diaz"))))
                .andExpect(resultado -> {
                    ConsultaFormulario formulario = formulario(resultado);
                    assertTrue(formulario.consultado());
                    assertEquals(taller.getId().toString(), formulario.tallerId());
                    assertEquals("Programación", formulario.inscriptos().get(0).taller());
                    assertEquals("Juan Perez", formulario.inscriptos().get(0).nombre());
                    assertEquals("12345678", formulario.inscriptos().get(0).documento());
                    assertEquals("Maria Gomez", formulario.inscriptos().get(1).nombre());
                    assertEquals("87654321", formulario.inscriptos().get(1).documento());
                    assertEquals(2, formulario.inscriptos().size());
                    assertEquals(2, formulario.totalInscriptos());
                });

        assertEquals(2, inscripciones.countByTallerAndEstado(taller, EstadoInscripcion.VIGENTE));
        assertEquals(1, inscripciones.countByTallerAndEstado(taller, EstadoInscripcion.CANCELADA));
    }

    @Test
    @UseCase(id = "UC-004", businessRules = {"BR-003", "BR-004"})
    void filtraPorRangoDeFechaInclusivoYAbarcaTodosLosTalleresCuandoNoSeEligeUno()
            throws Exception {
        Taller marzo = crearTaller("Marzo", LocalDate.of(2026, 3, 10));
        Taller junio = crearTaller("Junio", LocalDate.of(2026, 6, 15));
        Taller septiembre = crearTaller("Septiembre", LocalDate.of(2026, 9, 20));
        crearInscripto(marzo, "Ana Marzo", "30000001");
        crearInscripto(junio, "Bruno Junio", "30000002");
        crearInscripto(septiembre, "Carla Septiembre", "30000003");

        mockMvc.perform(get("/talleres")
                        .param("consultado", "true")
                        .param("desde", "2026-03-10")
                        .param("hasta", "2026-06-15"))
                .andExpect(status().isOk())
                .andExpect(view().name("consultar/inscriptos"))
                .andExpect(content().string(not(containsString("Carla Septiembre"))))
                .andExpect(resultado -> {
                    ConsultaFormulario formulario = formulario(resultado);
                    assertTrue(formulario.consultado());
                    assertEquals("", formulario.tallerId());
                    assertEquals("2026-03-10", formulario.desde());
                    assertEquals("2026-06-15", formulario.hasta());
                    assertEquals(2, formulario.inscriptos().size());
                    assertEquals("Ana Marzo", formulario.inscriptos().get(0).nombre());
                    assertEquals("Bruno Junio", formulario.inscriptos().get(1).nombre());
                });
    }

    @Test
    @UseCase(id = "UC-004", businessRules = {"BR-005"})
    void conservaLosFiltrosAlCambiarDePagina() throws Exception {
        Taller taller = crearTaller("Programación", LocalDate.of(2026, 12, 20));
        for (int i = 1; i <= 12; i++) {
            crearInscripto(taller, "Inscripto " + i, String.format("400000%02d", i));
        }

        mockMvc.perform(get("/talleres")
                        .param("consultado", "true")
                        .param("tallerId", taller.getId().toString()))
                .andExpect(resultado -> {
                    ConsultaFormulario formulario = formulario(resultado);
                    assertEquals(10, formulario.inscriptos().size());
                    assertEquals(0, formulario.pagina());
                    assertEquals(2, formulario.totalPaginas());
                    assertEquals(12, formulario.totalInscriptos());
                });

        mockMvc.perform(get("/talleres")
                        .param("consultado", "true")
                        .param("tallerId", taller.getId().toString())
                        .param("pagina", "1"))
                .andExpect(resultado -> {
                    ConsultaFormulario formulario = formulario(resultado);
                    assertEquals(1, formulario.pagina());
                    assertEquals(2, formulario.totalPaginas());
                    assertEquals(taller.getId().toString(), formulario.tallerId(),
                            "Conserva el taller elegido");
                    assertEquals(2, formulario.inscriptos().size());
                    assertEquals("Inscripto 11", formulario.inscriptos().get(0).nombre());
                    assertEquals("Inscripto 12", formulario.inscriptos().get(1).nombre());
                });
    }

    @Test
    @UseCase(id = "UC-004", scenario = "A1: Rango de fechas inválido",
            businessRules = {"BR-004"})
    void rechazaElRangoConDesdePosteriorAlHasta() throws Exception {
        Taller taller = crearTaller("Programación", LocalDate.of(2026, 12, 20));
        crearInscripto(taller, "Juan Perez", "12345678");

        mockMvc.perform(get("/talleres")
                        .param("consultado", "true")
                        .param("tallerId", taller.getId().toString())
                        .param("desde", "2026-12-20")
                        .param("hasta", "2026-12-10"))
                .andExpect(status().isOk())
                .andExpect(view().name("consultar/inscriptos"))
                .andExpect(content().string(containsString("El rango de fechas es inválido.")))
                .andExpect(resultado -> {
                    ConsultaFormulario formulario = formulario(resultado);
                    assertFalse(formulario.consultado());
                    assertEquals(taller.getId().toString(), formulario.tallerId(),
                            "Conserva el taller ingresado");
                    assertEquals("2026-12-20", formulario.desde(), "Conserva el desde ingresado");
                    assertEquals("2026-12-10", formulario.hasta(), "Conserva el hasta ingresado");
                    assertTrue(formulario.inscriptos().isEmpty());
                });

        assertEquals(1, inscripciones.countByTallerAndEstado(taller, EstadoInscripcion.VIGENTE));
    }

    @Test
    @UseCase(id = "UC-004", scenario = "A1: Rango de fechas inválido",
            businessRules = {"BR-004"})
    void rechazaUnaFechaConFormatoInvalido() throws Exception {
        Taller taller = crearTaller("Programación", LocalDate.of(2026, 12, 20));
        crearInscripto(taller, "Juan Perez", "12345678");

        mockMvc.perform(get("/talleres")
                        .param("consultado", "true")
                        .param("tallerId", taller.getId().toString())
                        .param("desde", "no-es-una-fecha"))
                .andExpect(status().isOk())
                .andExpect(view().name("consultar/inscriptos"))
                .andExpect(content().string(containsString("El rango de fechas es inválido.")))
                .andExpect(resultado -> {
                    ConsultaFormulario formulario = formulario(resultado);
                    assertFalse(formulario.consultado());
                    assertEquals("no-es-una-fecha", formulario.desde(),
                            "Conserva el desde ingresado");
                    assertTrue(formulario.inscriptos().isEmpty());
                });

        assertEquals(1, inscripciones.countByTallerAndEstado(taller, EstadoInscripcion.VIGENTE));
    }

    @Test
    @UseCase(id = "UC-004", scenario = "A2: Sin inscriptos para los filtros",
            businessRules = {"BR-001"})
    void avisaCuandoNoHayInscriptosVigentesParaLosFiltros() throws Exception {
        Taller taller = crearTaller("Programación", LocalDate.of(2026, 12, 20));
        crearCancelado(taller, "Pedro Diaz", "11223344");

        mockMvc.perform(get("/talleres")
                        .param("consultado", "true")
                        .param("tallerId", taller.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(view().name("consultar/inscriptos"))
                .andExpect(content().string(containsString(
                        "No hay inscriptos vigentes para los filtros aplicados.")))
                .andExpect(resultado -> {
                    ConsultaFormulario formulario = formulario(resultado);
                    assertTrue(formulario.consultado());
                    assertTrue(formulario.inscriptos().isEmpty());
                });

        assertEquals(0, inscripciones.countByTallerAndEstado(taller, EstadoInscripcion.VIGENTE));
        assertEquals(1, inscripciones.countByTallerAndEstado(taller, EstadoInscripcion.CANCELADA));
    }

    @Test
    @UseCase(id = "UC-004", scenario = "A3: El bedel abandona la consulta")
    void descartaLaConsultaCuandoElBedelAbandonaElFormulario() throws Exception {
        Taller taller = crearTaller("Programación", LocalDate.of(2026, 12, 20));
        crearInscripto(taller, "Juan Perez", "12345678");

        mockMvc.perform(get("/talleres"))
                .andExpect(status().isOk())
                .andExpect(view().name("consultar/inscriptos"))
                .andExpect(content().string(containsString("Consultar inscriptos")))
                .andExpect(resultado -> {
                    ConsultaFormulario formulario = formulario(resultado);
                    assertFalse(formulario.consultado(), "No se confirma la consulta");
                    assertTrue(formulario.inscriptos().isEmpty(), "No se muestran resultados");
                    assertEquals(1, formulario.talleres().size());
                    assertEquals(taller.getId(), formulario.talleres().get(0).id());
                });

        assertEquals(1, inscripciones.countByTallerAndEstado(taller, EstadoInscripcion.VIGENTE));
    }

    @Test
    @UseCase(id = "UC-004", scenario = "A4: El bedel descarga el listado en CSV",
            businessRules = {"BR-006"})
    void descargaTodosLosInscriptosFiltradosEnCsvSinModificarLosDatos() throws Exception {
        Taller taller = crearTaller("Programación", LocalDate.of(2026, 12, 20));
        for (int i = 1; i <= 12; i++) {
            crearInscripto(taller, "Inscripto " + i, String.format("500000%02d", i));
        }
        crearCancelado(taller, "Pedro Diaz", "11223344");
        Taller otro = crearTaller("Robótica", LocalDate.of(2026, 12, 21));
        crearInscripto(otro, "Otro Taller", "99999999");

        MvcResult resultado = mockMvc.perform(get("/talleres/csv")
                        .param("tallerId", taller.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(new MediaType("text", "csv")))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"inscriptos.csv\""))
                .andReturn();

        String csv = resultado.getResponse().getContentAsString(StandardCharsets.UTF_8);
        String[] filas = csv.split("\n");
        assertEquals(13, filas.length, "Encabezado más los doce inscriptos de la página completa");
        assertEquals("Taller,Nombre,Documento", filas[0],
                "Mismas columnas del listado");
        for (int i = 1; i <= 12; i++) {
            assertTrue(csv.contains("\"Inscripto " + i + "\""),
                    "Incluye los inscriptos fuera de la página visible");
        }
        assertFalse(csv.contains("Pedro Diaz"), "Excluye los cancelados");
        assertFalse(csv.contains("Otro Taller"), "Aplica el filtro por taller");

        assertEquals(12, inscripciones.countByTallerAndEstado(taller, EstadoInscripcion.VIGENTE),
                "La descarga no modifica los datos");
    }

    private Taller crearTaller(String nombre, LocalDate fechaInicio) {
        return talleres.save(new Taller(nombre, fechaInicio, fechaInicio.minusDays(10), 50,
                fechaInicio.minusDays(20)));
    }

    private void crearInscripto(Taller taller, String nombre, String documento) {
        inscripciones.save(new Inscripcion(taller, participante(nombre, documento)));
    }

    private void crearCancelado(Taller taller, String nombre, String documento) {
        Inscripcion cancelada = new Inscripcion(taller, participante(nombre, documento));
        cancelada.cancelar();
        inscripciones.save(cancelada);
    }

    private Participante participante(String nombre, String documento) {
        return participantes.save(new Participante(nombre, documento));
    }

    private ConsultaFormulario formulario(MvcResult resultado) {
        return (ConsultaFormulario) resultado.getModelAndView()
                .getModel().get("formulario");
    }
}
