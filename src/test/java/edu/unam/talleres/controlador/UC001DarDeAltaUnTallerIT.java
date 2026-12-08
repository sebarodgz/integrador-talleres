package edu.unam.talleres.controlador;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.regex.Pattern;

import edu.unam.talleres.RelojTestConfig;
import org.springframework.context.annotation.Import;
import java.time.Clock;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.AriaRole;
import edu.unam.talleres.UseCase;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(RelojTestConfig.class)
class UC001DarDeAltaUnTallerIT {

    private static final DateTimeFormatter FORMATO_FECHA =
            DateTimeFormatter.ofPattern("dd/MM/uuuu");

    private static final String MENSAJE_FECHA_LIMITE_INVALIDA =
            "La fecha límite de inscripción debe ser posterior a la fecha actual "
                    + "y no posterior a la fecha de inicio del taller.";

    private static Playwright playwright;
    private static Browser navegador;

    @LocalServerPort
    private int puerto;

    @Autowired
    private Clock clock;

    @Autowired
    private JdbcTemplate jdbc;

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
    void abrirLaPantallaDeAlta() {
        jdbc.update("delete from inscripcion");
        jdbc.update("delete from taller");
        contexto = navegador.newContext();
        pagina = contexto.newPage();
        pagina.navigate(url("/talleres/nuevo"));
    }

    @AfterEach
    void cerrarLaPantalla() {
        contexto.close();
    }

    @Test
    @UseCase(id = "UC-001")
    void debeMostrarElFormularioDeAlta() {
        assertThat(pagina.getByRole(AriaRole.HEADING,
                new Page.GetByRoleOptions().setName("Dar de alta un taller"))).isVisible();
        assertThat(pagina.getByLabel("Nombre")).isVisible();
        assertThat(pagina.getByLabel("Fecha de inicio")).isVisible();
        assertThat(pagina.getByLabel("Fecha límite de inscripción")).isVisible();
        assertThat(pagina.getByLabel("Cupo")).isVisible();
        assertThat(pagina.getByRole(AriaRole.BUTTON,
                new Page.GetByRoleOptions().setName("Dar de alta"))).isVisible();
    }

    @Test
    @UseCase(id = "UC-001", businessRules = {"BR-001", "BR-002", "BR-003", "BR-004"})
    void debeDarDeAltaElTallerYMostrarLaConfirmacion() {
        LocalDate fecha = LocalDate.now(clock).plusDays(10);

        completarFormulario("Programación", fecha, "20");
        confirmarElAlta();

        // El mensaje de confirmación viaja en la sesión: Tomcat agrega ;jsessionid
        // a la redirección cuando el navegador todavía no tiene la cookie.
        assertThat(pagina).hasURL(Pattern.compile(
                url("/talleres/nuevo") + "(;jsessionid=[0-9A-Fa-f]+)?"));
        assertThat(pagina.getByText("Taller dado de alta.")).isVisible();
        assertThat(pagina.getByLabel("Nombre")).hasValue("");
        assertThat(pagina.getByLabel("Fecha de inicio")).hasValue("");
        assertThat(pagina.getByLabel("Fecha límite de inscripción")).hasValue("");
        assertThat(pagina.getByLabel("Cupo")).hasValue("");

        assertEquals(1, contarTalleres());
        assertEquals("Programación",
                jdbc.queryForObject("select nombre from taller", String.class));
        assertEquals(fecha,
                jdbc.queryForObject("select fecha from taller", LocalDate.class));
        assertEquals(fecha.minusDays(1),
                jdbc.queryForObject("select fecha_limite_inscripcion from taller",
                        LocalDate.class));
        assertEquals(20,
                jdbc.queryForObject("select cupo from taller", Integer.class));
        // UC-001 BR-003: el taller nace abierto; no existe otro estado, así que la
        // fila creada es un taller que puede recibir inscripciones.
    }

    @Test
    @UseCase(id = "UC-001", scenario = "A1: Datos faltantes o inválidos",
            businessRules = {"BR-001", "BR-002"})
    void debeMostrarElErrorSinPerderLosDatosYContinuarElAlta() {
        LocalDate fecha = LocalDate.now(clock).plusDays(10);

        completarFormulario("Programación", fecha, "0");
        confirmarElAlta();

        assertThat(pagina.getByText(
                "El cupo debe ser un número entero mayor que cero y menor o igual a cien."))
                .isVisible();
        assertThat(pagina.getByLabel("Nombre")).hasValue("Programación");
        assertThat(pagina.getByLabel("Fecha de inicio")).hasValue(fecha.format(FORMATO_FECHA));
        assertThat(pagina.getByLabel("Fecha límite de inscripción"))
                .hasValue(fecha.minusDays(1).format(FORMATO_FECHA));
        assertThat(pagina.getByLabel("Cupo")).hasValue("0");
        assertEquals(0, contarTalleres(), "No se crea ningún taller");

        pagina.getByLabel("Cupo").fill("20");
        confirmarElAlta();

        assertThat(pagina.getByText("Taller dado de alta.")).isVisible();
        assertEquals(1, contarTalleres());
    }

    @Test
    @UseCase(id = "UC-001", scenario = "A2: Fecha límite de inscripción inválida",
            businessRules = {"BR-004"})
    void debeMostrarElErrorCuandoLaFechaLimiteEsInvalida() {
        LocalDate fecha = LocalDate.now(clock).plusDays(10);

        // No es posterior a la fecha actual.
        completarFormulario("Programación", fecha, "20", LocalDate.now(clock));
        confirmarElAlta();

        assertThat(pagina.getByText(MENSAJE_FECHA_LIMITE_INVALIDA)).isVisible();
        assertThat(pagina.getByLabel("Nombre")).hasValue("Programación");
        assertThat(pagina.getByLabel("Fecha de inicio")).hasValue(fecha.format(FORMATO_FECHA));
        assertThat(pagina.getByLabel("Fecha límite de inscripción"))
                .hasValue(LocalDate.now(clock).format(FORMATO_FECHA));
        assertThat(pagina.getByLabel("Cupo")).hasValue("20");
        assertEquals(0, contarTalleres(), "No se crea ningún taller");

        // Es posterior a la fecha de inicio del taller.
        completarFormulario("Programación", fecha, "20", fecha.plusDays(1));
        confirmarElAlta();

        assertThat(pagina.getByText(MENSAJE_FECHA_LIMITE_INVALIDA)).isVisible();
        assertThat(pagina.getByLabel("Nombre")).hasValue("Programación");
        assertEquals(0, contarTalleres(), "No se crea ningún taller");

        // Corrige la fecha límite y continúa el alta.
        pagina.getByLabel("Fecha límite de inscripción")
                .fill(fecha.minusDays(1).format(FORMATO_FECHA));
        confirmarElAlta();

        assertThat(pagina.getByText("Taller dado de alta.")).isVisible();
        assertEquals(1, contarTalleres());
    }

    @Test
    @UseCase(id = "UC-001", scenario = "A3: El bedel abandona el alta")
    void debeDescartarLosDatosCuandoElBedelAbandonaElAlta() {
        LocalDate fecha = LocalDate.now(clock).plusDays(10);
        completarFormulario("Programación", fecha, "20");

        menu().getByRole(AriaRole.LINK,
                new Locator.GetByRoleOptions().setName("Inicio")).click();
        assertThat(pagina.getByRole(AriaRole.HEADING,
                new Page.GetByRoleOptions().setName("Inscripción a talleres"))).isVisible();

        menu().getByRole(AriaRole.LINK,
                new Locator.GetByRoleOptions().setName("Dar de alta un taller")).click();

        assertThat(pagina.getByLabel("Nombre")).hasValue("");
        assertThat(pagina.getByLabel("Fecha de inicio")).hasValue("");
        assertThat(pagina.getByLabel("Fecha límite de inscripción")).hasValue("");
        assertThat(pagina.getByLabel("Cupo")).hasValue("");
        assertEquals(0, contarTalleres(), "No se crea ningún taller");
    }

    private void completarFormulario(String nombre, LocalDate fecha, String cupo) {
        completarFormulario(nombre, fecha, cupo, fecha.minusDays(1));
    }

    private void completarFormulario(String nombre, LocalDate fecha, String cupo,
            LocalDate fechaLimite) {
        pagina.getByLabel("Nombre").fill(nombre);
        pagina.getByLabel("Fecha de inicio").fill(fecha.format(FORMATO_FECHA));
        pagina.getByLabel("Fecha límite de inscripción")
                .fill(fechaLimite.format(FORMATO_FECHA));
        pagina.getByLabel("Cupo").fill(cupo);
    }

    private void confirmarElAlta() {
        pagina.getByRole(AriaRole.BUTTON,
                new Page.GetByRoleOptions().setName("Dar de alta")).click();
    }

    private Locator menu() {
        return pagina.getByRole(AriaRole.NAVIGATION,
                new Page.GetByRoleOptions().setName("Menú principal"));
    }

    private String url(String ruta) {
        return "http://localhost:" + puerto + ruta;
    }

    private int contarTalleres() {
        Integer total = jdbc.queryForObject("select count(*) from taller", Integer.class);
        return total == null ? 0 : total;
    }
}
