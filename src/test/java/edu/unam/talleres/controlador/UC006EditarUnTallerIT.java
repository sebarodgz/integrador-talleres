package edu.unam.talleres.controlador;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.regex.Pattern;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.AriaRole;
import edu.unam.talleres.RelojTestConfig;
import edu.unam.talleres.UseCase;
import edu.unam.talleres.modelo.EstadoInscripcion;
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

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(RelojTestConfig.class)
class UC006EditarUnTallerIT {

    private static final DateTimeFormatter FORMATO_FECHA =
            DateTimeFormatter.ofPattern("dd/MM/uuuu");

    private static final String MENSAJE_EXITO = "Taller editado.";
    private static final String MENSAJE_CUPO =
            "El cupo debe ser un número entero mayor que cero y menor o igual a cien.";
    private static final String MENSAJE_FECHA_LIMITE_INVALIDA =
            "La fecha límite de inscripción debe ser posterior a la fecha actual "
                    + "y no posterior a la fecha de inicio del taller.";
    private static final String MENSAJE_CUPO_MENOR =
            "El nuevo cupo no puede ser inferior a la cantidad de inscriptos vigentes del taller.";
    private static final String MENSAJE_CAMBIO =
            "El taller cambió y la edición no quedó hecha. Vuelva a seleccionar el taller.";

    private static Playwright playwright;
    private static Browser navegador;

    @LocalServerPort
    private int puerto;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private Clock clock;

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
    void abrirLaPantallaDeEdicion() {
        jdbc.update("delete from inscripcion");
        jdbc.update("delete from participante");
        jdbc.update("delete from taller");
        contexto = navegador.newContext();
        pagina = contexto.newPage();
        pagina.navigate(url("/talleres/editar"));
    }

    @AfterEach
    void cerrarLaPantalla() {
        contexto.close();
    }

    @Test
    @UseCase(id = "UC-006")
    void debeMostrarLosTalleresConSusDatosEInscriptosVigentes() {
        long tallerId = sembrarTaller("Programación", hoy().plusDays(30), hoy().plusDays(20), 5, false);
        sembrarInscripcion(tallerId, "Juan Perez", "12345678", EstadoInscripcion.VIGENTE);
        sembrarInscripcion(tallerId, "Maria Gomez", "87654321", EstadoInscripcion.CANCELADA);

        pagina.navigate(url("/talleres/editar"));

        assertThat(pagina.getByRole(AriaRole.HEADING,
                new Page.GetByRoleOptions().setName("Editar un taller"))).isVisible();

        Locator fila = pagina.getByRole(AriaRole.ROW)
                .filter(new Locator.FilterOptions().setHasText("Programación"));
        assertThat(fila).containsText("Programación");
        assertThat(fila).containsText(hoy().plusDays(30).format(FORMATO_FECHA));
        assertThat(fila).containsText(hoy().plusDays(20).format(FORMATO_FECHA));
        assertThat(fila).containsText("5");
        // Solo cuentan las inscripciones vigentes; la cancelada no se muestra.
        assertThat(fila.getByRole(AriaRole.CELL).nth(4)).hasText("1");

        elegirTaller();

        assertThat(pagina.getByRole(AriaRole.HEADING,
                new Page.GetByRoleOptions().setName("Datos del taller"))).isVisible();
        assertThat(pagina.getByLabel("Nombre")).hasValue("Programación");
        assertThat(pagina.getByLabel("Fecha de inicio"))
                .hasValue(hoy().plusDays(30).format(FORMATO_FECHA));
        assertThat(pagina.getByLabel("Fecha límite de inscripción"))
                .hasValue(hoy().plusDays(20).format(FORMATO_FECHA));
        assertThat(pagina.getByLabel("Cupo")).hasValue("5");
    }

    @Test
    @UseCase(id = "UC-006", businessRules = {"BR-001", "BR-002", "BR-003", "BR-005"})
    void debeEditarElTallerYConservarLasInscripciones() {
        long tallerId = sembrarTaller("Programación", hoy().plusDays(30), hoy().plusDays(20), 5, false);
        sembrarInscripcion(tallerId, "Juan Perez", "12345678", EstadoInscripcion.VIGENTE);
        sembrarInscripcion(tallerId, "Maria Gomez", "87654321", EstadoInscripcion.CANCELADA);

        pagina.navigate(url("/talleres/editar"));
        elegirTaller();

        LocalDate nuevaFecha = hoy().plusDays(40);
        LocalDate nuevaFechaLimite = hoy().plusDays(25);
        pagina.getByLabel("Nombre").fill("Programación Avanzada");
        pagina.getByLabel("Fecha de inicio").fill(nuevaFecha.format(FORMATO_FECHA));
        pagina.getByLabel("Fecha límite de inscripción")
                .fill(nuevaFechaLimite.format(FORMATO_FECHA));
        pagina.getByLabel("Cupo").fill("8");
        guardar();

        assertThat(pagina).hasURL(Pattern.compile(
                url("/talleres/editar") + "(;jsessionid=[0-9A-Fa-f]+)?\\?tallerId=" + tallerId));
        assertThat(pagina.getByText(MENSAJE_EXITO)).isVisible();

        assertEquals("Programación Avanzada", nombreDe(tallerId));
        assertEquals(nuevaFecha, fechaDe(tallerId));
        assertEquals(nuevaFechaLimite, fechaLimiteDe(tallerId));
        assertEquals(8, cupoDe(tallerId));
        // BR-005: las inscripciones existentes se conservan sin cancelarse ni modificarse.
        assertEquals(1, contarInscripciones(tallerId, EstadoInscripcion.VIGENTE));
        assertEquals(1, contarInscripciones(tallerId, EstadoInscripcion.CANCELADA));
    }

    @Test
    @UseCase(id = "UC-006", scenario = "A1: Datos faltantes o inválidos",
            businessRules = {"BR-001", "BR-002"})
    void debeMostrarElErrorSinPerderLosDatosYContinuarLaEdicion() {
        long tallerId = sembrarTaller("Programación", hoy().plusDays(30), hoy().plusDays(20), 5, false);

        pagina.navigate(url("/talleres/editar"));
        elegirTaller();
        pagina.getByLabel("Nombre").fill("Programación Avanzada");
        pagina.getByLabel("Cupo").fill("0");
        guardar();

        assertThat(pagina.getByText(MENSAJE_CUPO)).isVisible();
        assertThat(pagina.getByLabel("Nombre")).hasValue("Programación Avanzada");
        assertThat(pagina.getByLabel("Fecha de inicio"))
                .hasValue(hoy().plusDays(30).format(FORMATO_FECHA));
        assertThat(pagina.getByLabel("Fecha límite de inscripción"))
                .hasValue(hoy().plusDays(20).format(FORMATO_FECHA));
        assertThat(pagina.getByLabel("Cupo")).hasValue("0");
        assertEquals("Programación", nombreDe(tallerId), "El taller no cambia");
        assertEquals(5, cupoDe(tallerId), "El cupo no cambia");

        pagina.getByLabel("Cupo").fill("8");
        guardar();

        assertThat(pagina.getByText(MENSAJE_EXITO)).isVisible();
        assertEquals("Programación Avanzada", nombreDe(tallerId));
        assertEquals(8, cupoDe(tallerId));
    }

    @Test
    @UseCase(id = "UC-006", scenario = "A2: Fecha límite de inscripción inválida",
            businessRules = {"BR-003"})
    void debeMostrarElErrorCuandoLaFechaLimiteEsInvalida() {
        long tallerId = sembrarTaller("Programación", hoy().plusDays(30), hoy().plusDays(20), 5, false);

        pagina.navigate(url("/talleres/editar"));
        elegirTaller();
        // No es posterior a la fecha actual.
        pagina.getByLabel("Fecha límite de inscripción").fill(hoy().format(FORMATO_FECHA));
        guardar();

        assertThat(pagina.getByText(MENSAJE_FECHA_LIMITE_INVALIDA)).isVisible();
        assertThat(pagina.getByLabel("Nombre")).hasValue("Programación");
        assertThat(pagina.getByLabel("Fecha límite de inscripción"))
                .hasValue(hoy().format(FORMATO_FECHA));
        assertEquals(hoy().plusDays(20), fechaLimiteDe(tallerId),
                "La fecha límite de inscripción no cambia");

        // Es posterior a la fecha de inicio del taller.
        pagina.getByLabel("Fecha límite de inscripción")
                .fill(hoy().plusDays(31).format(FORMATO_FECHA));
        guardar();

        assertThat(pagina.getByText(MENSAJE_FECHA_LIMITE_INVALIDA)).isVisible();
        assertEquals(hoy().plusDays(20), fechaLimiteDe(tallerId),
                "La fecha límite de inscripción no cambia");

        // Corrige la fecha límite y continúa la edición.
        pagina.getByLabel("Fecha límite de inscripción")
                .fill(hoy().plusDays(25).format(FORMATO_FECHA));
        guardar();

        assertThat(pagina.getByText(MENSAJE_EXITO)).isVisible();
        assertEquals(hoy().plusDays(25), fechaLimiteDe(tallerId));
    }

    @Test
    @UseCase(id = "UC-006", scenario = "A3: Nuevo cupo menor que los inscriptos vigentes",
            businessRules = {"BR-004", "BR-005"})
    void debeMostrarElErrorCuandoElCupoEsMenorQueLosInscriptosVigentes() {
        long tallerId = sembrarTaller("Programación", hoy().plusDays(30), hoy().plusDays(20), 5, false);
        sembrarInscripcion(tallerId, "Juan Perez", "12345678", EstadoInscripcion.VIGENTE);
        sembrarInscripcion(tallerId, "Maria Gomez", "87654321", EstadoInscripcion.VIGENTE);
        sembrarInscripcion(tallerId, "Pedro Diaz", "11223344", EstadoInscripcion.CANCELADA);

        pagina.navigate(url("/talleres/editar"));
        elegirTaller();
        pagina.getByLabel("Cupo").fill("1");
        guardar();

        assertThat(pagina.getByText(MENSAJE_CUPO_MENOR)).isVisible();
        assertThat(pagina.getByLabel("Cupo")).hasValue("1");
        assertEquals(5, cupoDe(tallerId), "El cupo no cambia");
        assertEquals(2, contarInscripciones(tallerId, EstadoInscripcion.VIGENTE));
        assertEquals(1, contarInscripciones(tallerId, EstadoInscripcion.CANCELADA));

        pagina.getByLabel("Cupo").fill("3");
        guardar();

        assertThat(pagina.getByText(MENSAJE_EXITO)).isVisible();
        assertEquals(3, cupoDe(tallerId));
    }

    @Test
    @UseCase(id = "UC-006", scenario = "A4: Conflicto de concurrencia")
    void debeRechazarLaEdicionCuandoElTallerCambioDesdeSuEleccion() {
        long tallerId = sembrarTaller("Programación", hoy().plusDays(30), hoy().plusDays(20), 5, false);

        pagina.navigate(url("/talleres/editar"));
        elegirTaller();
        pagina.getByLabel("Nombre").fill("Programación Avanzada");

        // El taller cambia entre la elección y la confirmación.
        jdbc.update("update taller set version = version + 1 where id = ?", tallerId);

        guardar();

        assertThat(pagina.getByText(MENSAJE_CAMBIO)).isVisible();
        assertThat(pagina.getByLabel("Nombre")).hasValue("Programación Avanzada");
        assertThat(pagina.getByLabel("Cupo")).hasValue("5");
        assertEquals("Programación", nombreDe(tallerId), "La edición no quedó hecha");
        assertEquals(5, cupoDe(tallerId), "El cupo no cambia");
    }

    @Test
    @UseCase(id = "UC-006", scenario = "A5: El bedel abandona la edición")
    void debeDescartarLosDatosCuandoElBedelAbandonaLaEdicion() {
        long tallerId = sembrarTaller("Programación", hoy().plusDays(30), hoy().plusDays(20), 5, false);

        pagina.navigate(url("/talleres/editar"));
        elegirTaller();
        pagina.getByLabel("Nombre").fill("Programación Avanzada");

        menu().getByRole(AriaRole.LINK,
                new Locator.GetByRoleOptions().setName("Inicio").setExact(true)).click();
        assertThat(pagina.getByRole(AriaRole.HEADING,
                new Page.GetByRoleOptions().setName("Inscripción a talleres"))).isVisible();

        menu().getByRole(AriaRole.LINK,
                new Locator.GetByRoleOptions().setName("Editar un taller").setExact(true)).click();

        assertThat(pagina.getByRole(AriaRole.HEADING,
                new Page.GetByRoleOptions().setName("Editar un taller"))).isVisible();
        assertThat(pagina.getByLabel("Nombre")).hasCount(0);
        assertEquals("Programación", nombreDe(tallerId), "El taller no cambia");
        assertEquals(5, cupoDe(tallerId), "El cupo no cambia");
    }

    private void elegirTaller() {
        pagina.getByRole(AriaRole.LINK,
                new Page.GetByRoleOptions().setName("Editar").setExact(true)).click();
    }

    private void guardar() {
        pagina.getByRole(AriaRole.BUTTON,
                new Page.GetByRoleOptions().setName("Guardar").setExact(true)).click();
    }

    private Locator menu() {
        return pagina.getByRole(AriaRole.NAVIGATION,
                new Page.GetByRoleOptions().setName("Menú principal"));
    }

    private LocalDate hoy() {
        return LocalDate.now(clock);
    }

    private String url(String ruta) {
        return "http://localhost:" + puerto + ruta;
    }

    private long sembrarTaller(String nombre, LocalDate fecha, LocalDate fechaLimite, int cupo,
            boolean cerradas) {
        jdbc.update("insert into taller (nombre, fecha, fecha_limite_inscripcion, cupo, "
                        + "inscripciones_cerradas, version) values (?, ?, ?, ?, ?, 0)",
                nombre, fecha, fechaLimite, cupo, cerradas);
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

    private String nombreDe(long tallerId) {
        return jdbc.queryForObject("select nombre from taller where id = ?", String.class, tallerId);
    }

    private LocalDate fechaDe(long tallerId) {
        return jdbc.queryForObject("select fecha from taller where id = ?", LocalDate.class,
                tallerId);
    }

    private LocalDate fechaLimiteDe(long tallerId) {
        return jdbc.queryForObject("select fecha_limite_inscripcion from taller where id = ?",
                LocalDate.class, tallerId);
    }

    private int cupoDe(long tallerId) {
        return jdbc.queryForObject("select cupo from taller where id = ?", Integer.class, tallerId);
    }

    private int contarInscripciones(long tallerId, EstadoInscripcion estado) {
        Integer total = jdbc.queryForObject(
                "select count(*) from inscripcion where taller_id = ? and estado = ?",
                Integer.class, tallerId, estado.name());
        return total == null ? 0 : total;
    }
}
