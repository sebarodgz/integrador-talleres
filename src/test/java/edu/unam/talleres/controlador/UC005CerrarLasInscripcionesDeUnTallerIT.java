package edu.unam.talleres.controlador;

import java.time.Clock;
import java.time.LocalDate;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.AriaRole;
import edu.unam.talleres.RelojTestConfig;
import edu.unam.talleres.UseCase;
import edu.unam.talleres.modelo.EstadoInscripcion;
import edu.unam.talleres.modelo.Taller;
import edu.unam.talleres.repositorio.TallerRepository;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(RelojTestConfig.class)
class UC005CerrarLasInscripcionesDeUnTallerIT {

    private static final String MENSAJE_NO_HAY_TALLERES =
            "No hay talleres cuyas inscripciones puedan cerrarse manualmente.";
    private static final String MENSAJE_NO_CERRABLE =
            "El taller ya fue cerrado o alcanzó su fecha límite de inscripción y no puede "
                    + "cerrarse manualmente.";
    private static final String MENSAJE_CAMBIO =
            "El taller cambió y el cierre no quedó hecho.";

    private static Playwright playwright;
    private static Browser navegador;

    @LocalServerPort
    private int puerto;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private Clock clock;

    @MockitoSpyBean
    private TallerRepository talleres;

    private BrowserContext contexto;
    private Page pagina;

    @BeforeAll
    static void lanzarElNavegador() {
        playwright = Playwright.create();
        navegador = playwright.chromium().launch();
    }

    @AfterAll
    static void cerrarElNavegador() {
        if (navegador != null) {
            navegador.close();
        }
        if (playwright != null) {
            playwright.close();
        }
    }

    @BeforeEach
    void abrirLaPantallaDeCierre() {
        jdbc.update("delete from inscripcion");
        jdbc.update("delete from participante");
        jdbc.update("delete from taller");
        contexto = navegador.newContext();
        pagina = contexto.newPage();
    }

    @AfterEach
    void cerrarLaPantalla() {
        contexto.close();
    }

    @Test
    @UseCase(id = "UC-005", businessRules = {"BR-001", "BR-002", "BR-003", "BR-004"})
    void cierraLasInscripcionesYConservaLasExistentes() {
        long tallerId = sembrarTaller("Programación", fechaLimiteAbierta(), false);
        sembrarInscripcion(tallerId, "Juan Perez", "12345678", EstadoInscripcion.VIGENTE);
        sembrarInscripcion(tallerId, "Maria Gomez", "87654321", EstadoInscripcion.CANCELADA);

        pagina.navigate(url("/inscripciones/cerrar"));

        assertThat(pagina.getByRole(AriaRole.HEADING,
                new Page.GetByRoleOptions().setName("Cerrar las inscripciones de un taller")))
                .isVisible();
        assertThat(pagina.getByLabel("Taller")).containsText("Programación");

        pagina.getByLabel("Taller").selectOption(String.valueOf(tallerId));
        pagina.getByRole(AriaRole.BUTTON,
                new Page.GetByRoleOptions().setName("Cerrar inscripciones").setExact(true)).click();

        assertThat(pagina.getByText("Inscripciones cerradas.")).isVisible();
        assertTrue(estaCerrado(tallerId), "El taller queda con las inscripciones cerradas");
        // BR-003: las inscripciones existentes se conservan sin cancelarse ni modificarse.
        assertEquals(1, contarInscripciones(tallerId, EstadoInscripcion.VIGENTE));
        assertEquals(1, contarInscripciones(tallerId, EstadoInscripcion.CANCELADA));
    }

    @Test
    @UseCase(id = "UC-005", scenario = "A1: No hay talleres que puedan cerrarse",
            businessRules = {"BR-004"})
    void avisaCuandoNoHayTalleresQuePuedanCerrarse() {
        long cerrado = sembrarTaller("Cerrado", fechaLimiteAbierta(), true);
        long vencido = sembrarTaller("Vencido", LocalDate.now(clock).minusDays(1), false);

        pagina.navigate(url("/inscripciones/cerrar"));

        assertThat(pagina.getByText(MENSAJE_NO_HAY_TALLERES)).isVisible();
        assertThat(pagina.getByLabel("Taller")).hasCount(0);
        assertTrue(estaCerrado(cerrado), "El taller cerrado no cambia");
        assertFalse(estaCerrado(vencido), "El taller vencido no se cierra");
    }

    @Test
    @UseCase(id = "UC-005", scenario = "A2: El taller ya no puede cerrarse manualmente",
            businessRules = {"BR-004"})
    void avisaCuandoElTallerDejaDePoderCerrarseAntesDeConfirmar() {
        long tallerId = sembrarTaller("Programación", fechaLimiteAbierta(), false);

        pagina.navigate(url("/inscripciones/cerrar"));
        pagina.getByLabel("Taller").selectOption(String.valueOf(tallerId));

        // El taller se cierra entre la elección y la confirmación.
        jdbc.update("update taller set inscripciones_cerradas = true where id = ?", tallerId);

        pagina.getByRole(AriaRole.BUTTON,
                new Page.GetByRoleOptions().setName("Cerrar inscripciones").setExact(true)).click();

        assertThat(pagina.getByText(MENSAJE_NO_CERRABLE)).isVisible();
        assertTrue(estaCerrado(tallerId), "El taller ya estaba cerrado y no cambia");
    }

    @Test
    @UseCase(id = "UC-005", scenario = "A3: El taller cambió durante la confirmación")
    void avisaCuandoElTallerCambioDuranteLaConfirmacion() {
        long tallerId = sembrarTaller("Programación", fechaLimiteAbierta(), false);

        doThrow(new ObjectOptimisticLockingFailureException(Taller.class, tallerId))
                .when(talleres).buscarParaInscribir(anyLong());

        pagina.navigate(url("/inscripciones/cerrar"));
        pagina.getByLabel("Taller").selectOption(String.valueOf(tallerId));
        pagina.getByRole(AriaRole.BUTTON,
                new Page.GetByRoleOptions().setName("Cerrar inscripciones").setExact(true)).click();

        assertThat(pagina.getByText(MENSAJE_CAMBIO)).isVisible();
        assertFalse(estaCerrado(tallerId), "El cierre no quedó hecho");
    }

    @Test
    @UseCase(id = "UC-005", scenario = "A4: El bedel abandona el cierre")
    void abandonaElCierreSinCambiarElEstado() {
        long tallerId = sembrarTaller("Programación", fechaLimiteAbierta(), false);

        pagina.navigate(url("/inscripciones/cerrar"));
        assertThat(pagina.getByLabel("Taller")).containsText("Programación");

        menu().getByRole(AriaRole.LINK,
                new Locator.GetByRoleOptions().setName("Inicio").setExact(true)).click();

        assertThat(pagina.getByRole(AriaRole.HEADING,
                new Page.GetByRoleOptions().setName("Inscripción a talleres"))).isVisible();
        assertFalse(estaCerrado(tallerId), "El taller sigue abierto");
    }

    private LocalDate fechaLimiteAbierta() {
        return LocalDate.now(clock).plusDays(5);
    }

    private long sembrarTaller(String nombre, LocalDate fechaLimite, boolean cerradas) {
        jdbc.update("insert into taller (nombre, fecha, fecha_limite_inscripcion, cupo, "
                        + "inscripciones_cerradas, version) values (?, ?, ?, ?, ?, 0)",
                nombre, fechaLimite.plusDays(10), fechaLimite, 5, cerradas);
        Long id = jdbc.queryForObject("select id from taller where nombre = ?", Long.class, nombre);
        return id == null ? 0 : id;
    }

    private void sembrarInscripcion(long tallerId, String nombre, String documento,
            EstadoInscripcion estado) {
        jdbc.update("insert into participante (nombre, documento) values (?, ?)",
                nombre, documento);
        Long participanteId = jdbc.queryForObject(
                "select id from participante where documento = ?", Long.class, documento);
        jdbc.update("insert into inscripcion (taller_id, participante_id, estado) "
                        + "values (?, ?, ?)",
                tallerId, participanteId, estado.name());
    }

    private Locator menu() {
        return pagina.getByRole(AriaRole.NAVIGATION,
                new Page.GetByRoleOptions().setName("Menú principal"));
    }

    private String url(String ruta) {
        return "http://localhost:" + puerto + ruta;
    }

    private boolean estaCerrado(long tallerId) {
        Boolean cerradas = jdbc.queryForObject(
                "select inscripciones_cerradas from taller where id = ?", Boolean.class, tallerId);
        return Boolean.TRUE.equals(cerradas);
    }

    private int contarInscripciones(long tallerId, EstadoInscripcion estado) {
        Integer total = jdbc.queryForObject(
                "select count(*) from inscripcion where taller_id = ? and estado = ?",
                Integer.class, tallerId, estado.name());
        return total == null ? 0 : total;
    }
}
