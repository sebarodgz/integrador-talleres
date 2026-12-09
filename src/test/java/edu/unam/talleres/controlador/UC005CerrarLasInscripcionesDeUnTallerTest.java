package edu.unam.talleres.controlador;

import java.time.Clock;
import java.time.LocalDate;

import edu.unam.talleres.RelojTestConfig;
import edu.unam.talleres.UseCase;
import edu.unam.talleres.dto.FormularioCierre;
import edu.unam.talleres.modelo.EstadoInscripcion;
import edu.unam.talleres.modelo.Taller;
import edu.unam.talleres.repositorio.TallerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
class UC005CerrarLasInscripcionesDeUnTallerTest {

    private static final String MENSAJE_NO_HAY_TALLERES =
            "No hay talleres cuyas inscripciones puedan cerrarse manualmente.";
    private static final String MENSAJE_NO_CERRABLE =
            "El taller ya fue cerrado o alcanzó su fecha límite de inscripción y no puede "
                    + "cerrarse manualmente.";
    private static final String MENSAJE_CAMBIO =
            "El taller cambió y el cierre no quedó hecho.";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private Clock clock;

    @MockitoSpyBean
    private TallerRepository talleres;

    private LocalDate hoy;

    @BeforeEach
    void limpiarBase() {
        jdbc.update("delete from inscripcion");
        jdbc.update("delete from participante");
        jdbc.update("delete from taller");
        // ADR-009: la fecha actual sale del reloj inyectado de la aplicación.
        hoy = LocalDate.now(clock);
    }

    @Test
    @UseCase(id = "UC-005", businessRules = {"BR-001", "BR-002", "BR-003", "BR-004"})
    void cierraLasInscripcionesYConservaLasExistentes() throws Exception {
        long tallerId = crearTaller("Programación", hoy.plusDays(5), false);
        crearInscripcion(tallerId, "Juan Perez", "12345678", EstadoInscripcion.VIGENTE);
        crearInscripcion(tallerId, "Maria Gomez", "87654321", EstadoInscripcion.CANCELADA);

        mockMvc.perform(post("/inscripciones/cerrar")
                        .param("tallerId", String.valueOf(tallerId)))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/inscripciones/cerrar"))
                .andExpect(flash().attribute("mensaje", "Inscripciones cerradas."));

        assertTrue(estaCerrado(tallerId), "El taller queda con las inscripciones cerradas");
        // BR-003: las inscripciones existentes no se cancelan ni se modifican.
        assertEquals(1, contarInscripciones(tallerId, EstadoInscripcion.VIGENTE));
        assertEquals(1, contarInscripciones(tallerId, EstadoInscripcion.CANCELADA));
    }

    @Test
    @UseCase(id = "UC-005", businessRules = {"BR-002"})
    void noAdmiteNuevasInscripcionesTrasElCierre() throws Exception {
        long tallerId = crearTaller("Programación", hoy.plusDays(5), false);

        mockMvc.perform(post("/inscripciones/cerrar")
                        .param("tallerId", String.valueOf(tallerId)))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(post("/inscripciones")
                        .param("tallerId", String.valueOf(tallerId))
                        .param("nombre", "Juan Perez")
                        .param("documento", "12345678"))
                .andExpect(status().isOk())
                .andExpect(view().name("inscribir/formulario"))
                .andExpect(content().string(containsString(
                        "La inscripción del taller ya está cerrada.")));

        assertEquals(0, contarInscripciones(tallerId), "No se crea ninguna inscripción");
    }

    @Test
    @UseCase(id = "UC-005", scenario = "A1: No hay talleres que puedan cerrarse",
            businessRules = {"BR-004"})
    void avisaCuandoNoHayTalleresQuePuedanCerrarse() throws Exception {
        long cerrado = crearTaller("Cerrado", hoy.plusDays(5), true);
        long vencido = crearTaller("Vencido", hoy.minusDays(1), false);

        MvcResult result = mockMvc.perform(get("/inscripciones/cerrar"))
                .andExpect(status().isOk())
                .andExpect(view().name("cerrar/formulario"))
                .andExpect(content().string(containsString(MENSAJE_NO_HAY_TALLERES)))
                .andReturn();

        FormularioCierre formulario = formulario(result);
        assertTrue(formulario.talleres().isEmpty(), "No se ofrecen talleres no cerrables");
        assertTrue(estaCerrado(cerrado), "El taller cerrado no cambia");
        assertFalse(estaCerrado(vencido), "El taller vencido no se cierra");
    }

    @Test
    @UseCase(id = "UC-005", scenario = "A2: El taller ya no puede cerrarse manualmente",
            businessRules = {"BR-004"})
    void noCierraUnTallerQueYaFueCerrado() throws Exception {
        long tallerId = crearTaller("Programación", hoy.plusDays(5), true);

        debeVolverAlFormularioConError(tallerId, MENSAJE_NO_CERRABLE);

        assertTrue(estaCerrado(tallerId), "El taller sigue cerrado");
    }

    @Test
    @UseCase(id = "UC-005", scenario = "A2: El taller ya no puede cerrarse manualmente",
            businessRules = {"BR-004"})
    void noCierraUnTallerConLaFechaLimiteVencida() throws Exception {
        long tallerId = crearTaller("Programación", hoy.minusDays(1), false);

        debeVolverAlFormularioConError(tallerId, MENSAJE_NO_CERRABLE);

        assertFalse(estaCerrado(tallerId), "El taller vencido no queda cerrado");
    }

    @Test
    @UseCase(id = "UC-005", scenario = "A3: El taller cambió durante la confirmación")
    void avisaCuandoElTallerCambioDuranteLaConfirmacion() throws Exception {
        long tallerId = crearTaller("Programación", hoy.plusDays(5), false);

        doThrow(new ObjectOptimisticLockingFailureException(Taller.class, tallerId))
                .when(talleres).buscarParaInscribir(anyLong());

        debeVolverAlFormularioConError(tallerId, MENSAJE_CAMBIO);

        assertFalse(estaCerrado(tallerId), "El cierre no quedó hecho");
    }

    @Test
    @UseCase(id = "UC-005", scenario = "A4: El bedel abandona el cierre")
    void abandonaElCierreSinCambiarElEstado() throws Exception {
        long tallerId = crearTaller("Programación", hoy.plusDays(5), false);

        MvcResult result = mockMvc.perform(get("/inscripciones/cerrar"))
                .andExpect(status().isOk())
                .andExpect(view().name("cerrar/formulario"))
                .andReturn();

        FormularioCierre formulario = formulario(result);
        assertEquals(1, formulario.talleres().size());
        assertEquals(Long.valueOf(tallerId), formulario.talleres().get(0).id());
        assertFalse(estaCerrado(tallerId), "El taller sigue abierto");
    }

    private void debeVolverAlFormularioConError(long tallerId, String error) throws Exception {
        MvcResult result = mockMvc.perform(post("/inscripciones/cerrar")
                        .param("tallerId", String.valueOf(tallerId)))
                .andExpect(status().isOk())
                .andExpect(view().name("cerrar/formulario"))
                .andExpect(content().string(containsString(error)))
                .andReturn();

        FormularioCierre formulario = formulario(result);
        assertEquals(error, formulario.error());
        assertEquals(String.valueOf(tallerId), formulario.tallerId(),
                "Conserva el taller elegido");
    }

    private FormularioCierre formulario(MvcResult result) {
        return (FormularioCierre) result.getModelAndView().getModel().get("formulario");
    }

    private long crearTaller(String nombre, LocalDate fechaLimite, boolean cerradas) {
        jdbc.update("insert into taller (nombre, fecha, fecha_limite_inscripcion, cupo, "
                        + "inscripciones_cerradas, version) values (?, ?, ?, ?, ?, 0)",
                nombre, hoy.plusDays(10), fechaLimite, 5, cerradas);
        return jdbc.queryForObject("select id from taller where nombre = ?", Long.class, nombre);
    }

    private void crearInscripcion(long tallerId, String nombre, String documento,
            EstadoInscripcion estado) {
        jdbc.update("insert into participante (nombre, documento) values (?, ?)",
                nombre, documento);
        Long participanteId = jdbc.queryForObject(
                "select id from participante where documento = ?", Long.class, documento);
        jdbc.update("insert into inscripcion (taller_id, participante_id, estado) "
                        + "values (?, ?, ?)",
                tallerId, participanteId, estado.name());
    }

    private boolean estaCerrado(long tallerId) {
        Boolean cerradas = jdbc.queryForObject(
                "select inscripciones_cerradas from taller where id = ?", Boolean.class, tallerId);
        return Boolean.TRUE.equals(cerradas);
    }

    private int contarInscripciones(long tallerId) {
        Integer total = jdbc.queryForObject(
                "select count(*) from inscripcion where taller_id = ?", Integer.class, tallerId);
        return total == null ? 0 : total;
    }

    private int contarInscripciones(long tallerId, EstadoInscripcion estado) {
        Integer total = jdbc.queryForObject(
                "select count(*) from inscripcion where taller_id = ? and estado = ?",
                Integer.class, tallerId, estado.name());
        return total == null ? 0 : total;
    }
}
