package edu.unam.talleres.controlador;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import edu.unam.talleres.RelojTestConfig;
import org.springframework.context.annotation.Import;

import edu.unam.talleres.UseCase;
import edu.unam.talleres.dto.FormularioInscripcion;
import edu.unam.talleres.dto.TallerOpcion;
import edu.unam.talleres.modelo.EstadoInscripcion;
import edu.unam.talleres.modelo.Inscripcion;
import edu.unam.talleres.modelo.Taller;
import edu.unam.talleres.repositorio.TallerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@Import(RelojTestConfig.class)
class UC002InscribirUnParticipanteTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private Clock clock;

    @MockitoSpyBean
    private TallerRepository talleres;

    @BeforeEach
    void limpiarBase() {
        jdbc.update("delete from inscripcion");
        jdbc.update("delete from participante");
        jdbc.update("delete from taller");
    }

    @Test
    @UseCase(id = "UC-002", businessRules = {"BR-005"})
    void debeMostrarElFormularioConLosTalleresAbiertos() throws Exception {
        long tallerId = crearTaller("Programación", 20);
        crearTallerCerrado("Robótica", 20);

        MvcResult result = mockMvc.perform(get("/inscripciones/nueva"))
                .andExpect(status().isOk())
                .andExpect(view().name("inscribir/formulario"))
                .andExpect(content().string(containsString("Inscribir un participante")))
                .andExpect(content().string(containsString("name=\"tallerId\"")))
                .andExpect(content().string(containsString("name=\"nombre\"")))
                .andExpect(content().string(containsString("name=\"documento\"")))
                .andExpect(content().string(containsString("Programación")))
                .andExpect(content().string(not(containsString("Robótica"))))
                .andReturn();

        FormularioInscripcion formulario = formularioDe(result);
        assertEquals(List.of(new TallerOpcion(tallerId, "Programación")), formulario.talleres());
        assertEquals("", formulario.tallerId());
        assertEquals("", formulario.nombre());
        assertEquals("", formulario.documento());
    }

    @Test
    @UseCase(id = "UC-002", businessRules = {"BR-001", "BR-002", "BR-003", "BR-004", "BR-005"})
    void debeInscribirAlParticipanteYMostrarLaConfirmacion() throws Exception {
        long tallerId = crearTaller("Programación", 2);

        mockMvc.perform(post("/inscripciones")
                        .param("tallerId", String.valueOf(tallerId))
                        .param("nombre", "Juan Perez")
                        .param("documento", "12345678"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/inscripciones/nueva"))
                .andExpect(flash().attribute("mensaje", "Participante inscripto."));

        assertEquals(1, contarInscripciones());
        assertEquals("Juan Perez", jdbc.queryForObject(
                "select p.nombre from inscripcion i join participante p on p.id = i.participante_id",
                String.class));
        assertEquals("12345678", jdbc.queryForObject(
                "select p.documento from inscripcion i join participante p on p.id = i.participante_id",
                String.class));
        assertEquals(EstadoInscripcion.VIGENTE.name(),
                jdbc.queryForObject("select estado from inscripcion", String.class));
        assertEquals(tallerId,
                jdbc.queryForObject("select taller_id from inscripcion", Long.class));

        mockMvc.perform(get("/inscripciones/nueva").flashAttr("mensaje", "Participante inscripto."))
                .andExpect(status().isOk())
                .andExpect(view().name("inscribir/formulario"))
                .andExpect(content().string(containsString("Participante inscripto.")));
    }


    @Test
    @UseCase(id = "UC-002", businessRules = {"BR-005"})
    void debePermitirLaInscripcionElDiaDeLaFechaLimite() throws Exception {
        LocalDate hoy = LocalDate.now(clock);

        long tallerId = crearTallerConFechaLimite(
            "Programación", 20, hoy);

        mockMvc.perform(get("/inscripciones/nueva"))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("Programación")));

        mockMvc.perform(post("/inscripciones")
                    .param("tallerId", String.valueOf(tallerId))
                    .param("nombre", "Juan Perez")
                    .param("documento", "12345678"))
            .andExpect(status().is3xxRedirection())
            .andExpect(redirectedUrl("/inscripciones/nueva"))
            .andExpect(flash().attribute(
                    "mensaje", "Participante inscripto."));

        assertEquals(1, contarInscripciones());
        assertEquals(EstadoInscripcion.VIGENTE.name(),
            jdbc.queryForObject(
                    "select estado from inscripcion", String.class));
    }

    @Test
    @UseCase(id = "UC-002", scenario = "A1: Datos faltantes o inválidos",
            businessRules = {"BR-001"})
    void debeRechazarLaInscripcionSinTaller() throws Exception {
        crearTaller("Programación", 20);

        FormularioInscripcion formulario = debeVolverAlFormularioConError(
                null, "Juan Perez", "12345678", "El taller es obligatorio.");

        assertEquals("", formulario.tallerId());
        assertEquals("Juan Perez", formulario.nombre());
        assertEquals("12345678", formulario.documento());
        assertEquals(0, contarInscripciones(), "No se crea ninguna inscripción");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "no-numerico"})
    @UseCase(id = "UC-002", scenario = "A1: Datos faltantes o inválidos",
            businessRules = {"BR-001"})
    void debeRechazarElTallerVacioONoNumerico(String tallerId) throws Exception {
        crearTaller("Programación", 20);

        debeVolverAlFormularioConError(
                tallerId, "Juan Perez", "12345678", "El taller es obligatorio.");

        assertEquals(0, contarInscripciones(), "No se crea ninguna inscripción");
    }

    @Test
    @UseCase(id = "UC-002", scenario = "A1: Datos faltantes o inválidos",
            businessRules = {"BR-001"})
    void debeRechazarUnTallerInexistente() throws Exception {
        crearTaller("Programación", 20);

        debeVolverAlFormularioConError(
                "999", "Juan Perez", "12345678", "El taller elegido no es válido.");

        assertEquals(0, contarInscripciones(), "No se crea ninguna inscripción");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    @UseCase(id = "UC-002", scenario = "A1: Datos faltantes o inválidos",
            businessRules = {"BR-001"})
    void debeRechazarElNombreVacio(String nombre) throws Exception {
        long tallerId = crearTaller("Programación", 20);

        FormularioInscripcion formulario = debeVolverAlFormularioConError(
                String.valueOf(tallerId), nombre, "12345678", "El nombre es obligatorio.");

        assertEquals("12345678", formulario.documento(), "Conserva los datos ingresados");
        assertEquals(0, contarInscripciones(), "No se crea ninguna inscripción");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    @UseCase(id = "UC-002", scenario = "A1: Datos faltantes o inválidos",
            businessRules = {"BR-001"})
    void debeRechazarElDocumentoVacio(String documento) throws Exception {
        long tallerId = crearTaller("Programación", 20);

        FormularioInscripcion formulario = debeVolverAlFormularioConError(
                String.valueOf(tallerId), "Juan Perez", documento, "El documento es obligatorio.");

        assertEquals("Juan Perez", formulario.nombre(), "Conserva los datos ingresados");
        assertEquals(0, contarInscripciones(), "No se crea ninguna inscripción");
    }

    @Test
    @UseCase(id = "UC-002", scenario = "A1: Datos faltantes o inválidos",
            businessRules = {"BR-001"})
    void debeRechazarElNombreDemasiadoLargo() throws Exception {
        long tallerId = crearTaller("Programación", 20);
        String nombre = "a".repeat(101);

        FormularioInscripcion formulario = debeVolverAlFormularioConError(
                String.valueOf(tallerId), nombre, "12345678",
                "El nombre no puede superar los 100 caracteres.");

        assertEquals(nombre, formulario.nombre(), "Conserva los datos ingresados");
        assertEquals("12345678", formulario.documento(), "Conserva los datos ingresados");
        assertEquals(0, contarInscripciones(), "No se crea ninguna inscripción");
    }

    @Test
    @UseCase(id = "UC-002", scenario = "A1: Datos faltantes o inválidos",
            businessRules = {"BR-001"})
    void debeRechazarElDocumentoDemasiadoLargo() throws Exception {
        long tallerId = crearTaller("Programación", 20);
        String documento = "1".repeat(10);

        FormularioInscripcion formulario = debeVolverAlFormularioConError(
                String.valueOf(tallerId), "Juan Perez", documento,
                "El documento no puede superar los 9 caracteres.");

        assertEquals("Juan Perez", formulario.nombre(), "Conserva los datos ingresados");
        assertEquals(documento, formulario.documento(), "Conserva los datos ingresados");
        assertEquals(0, contarInscripciones(), "No se crea ninguna inscripción");
    }

    @Test
    @UseCase(id = "UC-002", businessRules = {"BR-001"})
    void debeAceptarElNombreYElDocumentoEnElLimite() throws Exception {
        long tallerId = crearTaller("Programación", 20);
        String nombre = "a".repeat(100);
        String documento = "9".repeat(9);

        mockMvc.perform(post("/inscripciones")
                        .param("tallerId", String.valueOf(tallerId))
                        .param("nombre", nombre)
                        .param("documento", documento))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/inscripciones/nueva"));

        assertEquals(1, contarInscripciones());
        assertEquals(nombre, jdbc.queryForObject(
                "select p.nombre from inscripcion i join participante p on p.id = i.participante_id",
                String.class));
        assertEquals(documento, jdbc.queryForObject(
                "select p.documento from inscripcion i join participante p on p.id = i.participante_id",
                String.class));
    }

    @Test
    @UseCase(id = "UC-002", scenario = "A2: No hay talleres con inscripción abierta",
            businessRules = {"BR-005"})
    void debeAvisarCuandoNoHayTalleresConInscripcionAbierta() throws Exception {
        crearTallerCerrado("Programación", 20);

        MvcResult result = mockMvc.perform(get("/inscripciones/nueva"))
                .andExpect(status().isOk())
                .andExpect(view().name("inscribir/formulario"))
                .andExpect(content().string(containsString(
                        "No hay talleres con inscripción abierta.")))
                .andReturn();

        FormularioInscripcion formulario = formularioDe(result);
        assertEquals("No hay talleres con inscripción abierta.", formulario.error());
        assertTrue(formulario.talleres().isEmpty(), "No se ofrecen talleres cerrados");
        assertEquals(0, contarInscripciones(), "No se crea ninguna inscripción");
    }

    @Test
    @UseCase(id = "UC-002", businessRules = {"BR-005"})
    void debeOcultarElTallerCerradoManualmenteAunqueElPlazoSigaVigente() throws Exception {
        long tallerId = crearTaller("Programación", 20);
        crearTallerCerradoManualmente("Robótica", 20);

        MvcResult result = mockMvc.perform(get("/inscripciones/nueva"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Programación")))
                .andExpect(content().string(not(containsString("Robótica"))))
                .andReturn();

        FormularioInscripcion formulario = formularioDe(result);
        assertEquals(List.of(new TallerOpcion(tallerId, "Programación")), formulario.talleres());
    }

    @Test
    @UseCase(id = "UC-002", scenario = "A3: Cupo completo",
            businessRules = {"BR-002"})
    void debeRechazarLaInscripcionCuandoElCupoEstaCompleto() throws Exception {
        long tallerId = crearTaller("Programación", 1);
        crearInscripcion(tallerId, "Ana Gomez", "11111111", EstadoInscripcion.VIGENTE);

        FormularioInscripcion formulario = debeVolverAlFormularioConError(
                String.valueOf(tallerId), "Juan Perez", "12345678",
                "El taller ya no tiene lugar.");

        assertEquals("Juan Perez", formulario.nombre(), "Conserva los datos ingresados");
        assertEquals("12345678", formulario.documento(), "Conserva los datos ingresados");
        assertEquals(1, contarInscripciones(), "No se crea ninguna inscripción");
    }

    @Test
    @UseCase(id = "UC-002", businessRules = {"BR-002"})
    void debePermitirInscribirCuandoElCupoSeLibero() throws Exception {
        long tallerId = crearTaller("Programación", 1);
        crearInscripcion(tallerId, "Ana Gomez", "11111111", EstadoInscripcion.CANCELADA);

        mockMvc.perform(post("/inscripciones")
                        .param("tallerId", String.valueOf(tallerId))
                        .param("nombre", "Juan Perez")
                        .param("documento", "12345678"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/inscripciones/nueva"));

        assertEquals(2, contarInscripciones());
        assertEquals(1, contarVigentes(tallerId), "Solo la nueva queda vigente");
    }

    @Test
    @UseCase(id = "UC-002", scenario = "A4: Documento ya inscripto",
            businessRules = {"BR-003"})
    void debeRechazarLaInscripcionDuplicada() throws Exception {
        long tallerId = crearTaller("Programación", 5);
        crearInscripcion(tallerId, "Juan Perez", "12345678", EstadoInscripcion.VIGENTE);

        FormularioInscripcion formulario = debeVolverAlFormularioConError(
                String.valueOf(tallerId), "Juan Perez", "12345678",
                "La persona ya está inscripta en el taller.");

        assertEquals("Juan Perez", formulario.nombre(), "Conserva los datos ingresados");
        assertEquals("12345678", formulario.documento(), "Conserva los datos ingresados");
        assertEquals(1, contarInscripciones(), "No se crea una segunda inscripción");
    }

    @Test
    @UseCase(id = "UC-002", businessRules = {"BR-003"})
    void debePermitirInscribirDeNuevoElMismoDocumentoTrasUnaCancelacion() throws Exception {
        long tallerId = crearTaller("Programación", 5);
        crearInscripcion(tallerId, "Juan Perez", "12345678", EstadoInscripcion.CANCELADA);

        mockMvc.perform(post("/inscripciones")
                        .param("tallerId", String.valueOf(tallerId))
                        .param("nombre", "Juan Perez")
                        .param("documento", "12345678"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/inscripciones/nueva"));

        assertEquals(2, contarInscripciones(), "La cancelada se conserva como constancia");
        assertEquals(1, contarVigentes(tallerId), "La nueva inscripción queda vigente");
    }

    @Test
    @UseCase(id = "UC-002", scenario = "A5: La inscripción del taller ya no está abierta",
            businessRules = {"BR-005"})
    void debeRechazarLaInscripcionCuandoLaDelTallerYaEstaCerrada() throws Exception {
        long tallerId = crearTallerCerrado("Programación", 20);

        FormularioInscripcion formulario = debeVolverAlFormularioConError(
                String.valueOf(tallerId), "Juan Perez", "12345678",
                "La inscripción del taller ya está cerrada.");

        assertEquals("Juan Perez", formulario.nombre(), "Conserva los datos ingresados");
        assertEquals(0, contarInscripciones(), "No se crea ninguna inscripción");
    }

    @Test
    @UseCase(id = "UC-002", scenario = "A5: La inscripción del taller ya no está abierta",
            businessRules = {"BR-005"})
    void debeRechazarLaInscripcionEnUnTallerCerradoManualmente() throws Exception {
        long tallerId = crearTallerCerradoManualmente("Programación", 20);

        FormularioInscripcion formulario = debeVolverAlFormularioConError(
                String.valueOf(tallerId), "Juan Perez", "12345678",
                "La inscripción del taller ya está cerrada.");

        assertEquals("12345678", formulario.documento(), "Conserva los datos ingresados");
        assertEquals(0, contarInscripciones(), "No se crea ninguna inscripción");
    }

    @Test
    @UseCase(id = "UC-002", businessRules = {"BR-003"})
    void debePermitirElMismoDocumentoEnOtroTaller() throws Exception {
        long primero = crearTaller("Programación", 5);
        long segundo = crearTaller("Robótica", 5);
        crearInscripcion(primero, "Juan Perez", "12345678", EstadoInscripcion.VIGENTE);

        mockMvc.perform(post("/inscripciones")
                        .param("tallerId", String.valueOf(segundo))
                        .param("nombre", "Juan Perez")
                        .param("documento", "12345678"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/inscripciones/nueva"));

        assertEquals(2, contarInscripciones());
        assertEquals(1, contarVigentes(segundo));
    }

    @Test
    @UseCase(id = "UC-002", businessRules = {"BR-006"})
    void debeReutilizarElParticipanteYActualizarSuNombre() throws Exception {
        long tallerId = crearTaller("Programación", 5);
        crearParticipante("Juan Perez", "12345678");

        mockMvc.perform(post("/inscripciones")
                        .param("tallerId", String.valueOf(tallerId))
                        .param("nombre", "Juan Perez Gomez")
                        .param("documento", "12345678"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/inscripciones/nueva"));

        assertEquals(1, contarParticipantes(), "Se reutiliza el participante existente");
        assertEquals("Juan Perez Gomez", jdbc.queryForObject(
                "select nombre from participante where documento = ?",
                String.class, "12345678"), "Se actualiza el nombre registrado");
        assertEquals(1, contarInscripciones());
    }

    @Test
    @UseCase(id = "UC-002", scenario = "A6: El taller cambió durante la confirmación",
            businessRules = {"BR-001"})
    void debeAvisarCuandoElTallerCambioDuranteLaConfirmacion() throws Exception {
        long tallerId = crearTaller("Programación", 20);

        doThrow(new ObjectOptimisticLockingFailureException(Taller.class, tallerId))
                .when(talleres).buscarParaInscribir(anyLong());

        debeVolverAlFormularioConError(
                String.valueOf(tallerId), "Juan Perez", "12345678",
                "El taller cambió y la inscripción no quedó hecha.");

        assertEquals(0, contarInscripciones(), "No se crea ninguna inscripción");
    }

    @Test
    @UseCase(id = "UC-002", scenario = "A7: El bedel abandona la inscripción")
    void debeDescartarLosDatosCuandoElBedelAbandonaLaInscripcion() throws Exception {
        crearTaller("Programación", 20);

        mockMvc.perform(get("/inscripciones/nueva"))
                .andExpect(status().isOk())
                .andExpect(view().name("inscribir/formulario"));

        MvcResult result = mockMvc.perform(get("/inscripciones/nueva"))
                .andExpect(status().isOk())
                .andExpect(view().name("inscribir/formulario"))
                .andReturn();

        FormularioInscripcion formulario = formularioDe(result);
        assertEquals("", formulario.tallerId());
        assertEquals("", formulario.nombre());
        assertEquals("", formulario.documento());
        assertEquals(0, contarInscripciones(), "No se crea ninguna inscripción");
    }

    private FormularioInscripcion debeVolverAlFormularioConError(String tallerId, String nombre,
            String documento, String error) throws Exception {
        MockHttpServletRequestBuilder request = post("/inscripciones")
                .param("nombre", nombre)
                .param("documento", documento);
        if (tallerId != null) {
            request = request.param("tallerId", tallerId);
        }

        MvcResult result = mockMvc.perform(request)
                .andExpect(status().isOk())
                .andExpect(view().name("inscribir/formulario"))
                .andExpect(content().string(containsString(error)))
                .andReturn();

        FormularioInscripcion formulario = formularioDe(result);
        assertEquals(error, formulario.error());
        return formulario;
    }

    private FormularioInscripcion formularioDe(MvcResult result) {
        return (FormularioInscripcion) result.getModelAndView().getModel().get("formulario");
    }

    private long crearTaller(String nombre, int cupo) {
        return crearTallerConFechaLimite(nombre, cupo, LocalDate.now(clock).plusDays(5));
    }

    private long crearTallerCerrado(String nombre, int cupo) {
        return crearTallerConFechaLimite(nombre, cupo, LocalDate.now(clock).minusDays(1));
    }

    private long crearTallerCerradoManualmente(String nombre, int cupo) {
        jdbc.update("insert into taller (nombre, fecha, fecha_limite_inscripcion, cupo, "
                        + "inscripciones_cerradas, version) values (?, ?, ?, ?, true, 0)",
                nombre, LocalDate.now(clock).plusDays(10),
                LocalDate.now(clock).plusDays(5), cupo);
        return jdbc.queryForObject("select id from taller where nombre = ?", Long.class, nombre);
    }

    private long crearTallerConFechaLimite(String nombre, int cupo, LocalDate fechaLimite) {
        jdbc.update("insert into taller (nombre, fecha, fecha_limite_inscripcion, cupo, version) "
                        + "values (?, ?, ?, ?, 0)",
                nombre, LocalDate.now(clock).plusDays(10), fechaLimite, cupo);
        return jdbc.queryForObject("select id from taller where nombre = ?", Long.class, nombre);
    }

    private void crearInscripcion(long tallerId, String nombre, String documento,
            EstadoInscripcion estado) {
        crearParticipante(nombre, documento);
        Long participanteId = jdbc.queryForObject(
                "select id from participante where documento = ?", Long.class, documento);
        jdbc.update("insert into inscripcion (taller_id, participante_id, estado) values (?, ?, ?)",
                tallerId, participanteId, estado.name());
    }

    private void crearParticipante(String nombre, String documento) {
        jdbc.update("insert into participante (nombre, documento) values (?, ?)",
                nombre, documento);
    }

    private int contarParticipantes() {
        Integer total = jdbc.queryForObject("select count(*) from participante", Integer.class);
        return total == null ? 0 : total;
    }

    private int contarInscripciones() {
        Integer total = jdbc.queryForObject("select count(*) from inscripcion", Integer.class);
        return total == null ? 0 : total;
    }

    private int contarVigentes(long tallerId) {
        Integer total = jdbc.queryForObject(
                "select count(*) from inscripcion where taller_id = ? and estado = ?",
                Integer.class, tallerId, EstadoInscripcion.VIGENTE.name());
        return total == null ? 0 : total;
    }
}
