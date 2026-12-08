package edu.unam.talleres.controlador;

import java.time.LocalDate;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.AriaRole;
import edu.unam.talleres.UseCase;
import edu.unam.talleres.modelo.EstadoInscripcion;
import edu.unam.talleres.modelo.Inscripcion;
import edu.unam.talleres.modelo.Taller;
import edu.unam.talleres.repositorio.InscripcionRepository;
import edu.unam.talleres.repositorio.TallerRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class UC004ConsultarInscriptosIT {

    @LocalServerPort
    private int port;

    @Autowired
    private TallerRepository talleres;

    @Autowired
    private InscripcionRepository inscripciones;

    private Playwright playwright;

    private Browser browser;

    private BrowserContext context;

    private Page page;

    private String baseUrl;

    @BeforeEach
    void prepararNavegador() {
        inscripciones.deleteAll();
        talleres.deleteAll();
        baseUrl = "http://localhost:" + port;
        playwright = Playwright.create();
        browser = playwright.chromium().launch(new BrowserType.LaunchOptions().setHeadless(true));
        context = browser.newContext();
        page = context.newPage();
    }

    @AfterEach
    void cerrarNavegador() {
        if (context != null) {
            context.close();
        }
        if (browser != null) {
            browser.close();
        }
        if (playwright != null) {
            playwright.close();
        }
    }

    @Test
    @UseCase(id = "UC-004", businessRules = {"BR-001", "BR-002"})
    void consultaLosInscriptosVigentesDelTaller() {
        Taller taller = talleres.save(new Taller(
                "Programación",
                LocalDate.of(2026, 12, 20),
                LocalDate.of(2026, 12, 10),
                5,
                LocalDate.of(2026, 12, 1)));

        inscripciones.save(new Inscripcion(taller, "Juan Perez", "12345678"));
        inscripciones.save(new Inscripcion(taller, "Maria Gomez", "87654321"));
        Inscripcion cancelada = new Inscripcion(taller, "Pedro Diaz", "11223344");
        cancelada.cancelar();
        inscripciones.save(cancelada);

        page.navigate(baseUrl + "/talleres");

        assertThat(page.getByRole(AriaRole.HEADING,
                new Page.GetByRoleOptions().setName("Consultar inscriptos"))).isVisible();
        assertThat(page.getByLabel("Taller")).containsText("Programación");

        page.getByLabel("Taller").selectOption(taller.getId().toString());
        page.getByRole(AriaRole.BUTTON,
                new Page.GetByRoleOptions().setName("Consultar").setExact(true)).click();

        assertThat(page.getByRole(AriaRole.HEADING,
                new Page.GetByRoleOptions().setName("Inscriptos de Programación"))).isVisible();
        assertThat(page.getByRole(AriaRole.TABLE)).isVisible();
        assertThat(page.getByRole(AriaRole.CELL,
                new Page.GetByRoleOptions().setName("Juan Perez"))).isVisible();
        assertThat(page.getByRole(AriaRole.CELL,
                new Page.GetByRoleOptions().setName("12345678"))).isVisible();
        assertThat(page.getByRole(AriaRole.CELL,
                new Page.GetByRoleOptions().setName("Maria Gomez"))).isVisible();
        assertThat(page.getByRole(AriaRole.CELL,
                new Page.GetByRoleOptions().setName("87654321"))).isVisible();
        assertThat(page.getByText("Pedro Diaz")).hasCount(0);
        assertEquals(2, inscripciones.countByTallerAndEstado(taller, EstadoInscripcion.VIGENTE));
    }

    @Test
    @UseCase(id = "UC-004", scenario = "A1: Taller sin inscriptos vigentes",
            businessRules = {"BR-001"})
    void avisaCuandoElTallerNoTieneInscriptosVigentes() {
        Taller taller = talleres.save(new Taller(
                "Programación",
                LocalDate.of(2026, 12, 20),
                LocalDate.of(2026, 12, 10),
                5,
                LocalDate.of(2026, 12, 1)));
        
                Inscripcion cancelada = new Inscripcion(taller, "Pedro Diaz", "11223344");
        cancelada.cancelar();
        inscripciones.save(cancelada);

        page.navigate(baseUrl + "/talleres");
        page.getByLabel("Taller").selectOption(taller.getId().toString());
        page.getByRole(AriaRole.BUTTON,
                new Page.GetByRoleOptions().setName("Consultar").setExact(true)).click();

        assertThat(page.getByText("El taller no tiene inscriptos vigentes.")).isVisible();
        assertThat(page.getByText("Pedro Diaz")).hasCount(0);
        assertEquals(0, inscripciones.countByTallerAndEstado(taller, EstadoInscripcion.VIGENTE));
        assertEquals(1, inscripciones.countByTallerAndEstado(taller, EstadoInscripcion.CANCELADA));
    }

    @Test
    @UseCase(id = "UC-004", scenario = "A2: El bedel abandona la consulta")
    void abandonaLaConsultaSinElegirTaller() {
        Taller taller = talleres.save(new Taller(
                "Programación",
                LocalDate.of(2026, 12, 20),
                LocalDate.of(2026, 12, 10),
                5,
                LocalDate.of(2026, 12, 1)));
        inscripciones.save(new Inscripcion(taller, "Juan Perez", "12345678"));

        page.navigate(baseUrl + "/talleres");
        assertThat(page.getByLabel("Taller")).containsText("Programación");

        page.getByRole(AriaRole.LINK,
                new Page.GetByRoleOptions().setName("Inicio").setExact(true)).click();

        assertThat(page.getByRole(AriaRole.HEADING,
                new Page.GetByRoleOptions().setName("Inscripción a talleres"))).isVisible();
        assertEquals(1, inscripciones.countByTallerAndEstado(taller, EstadoInscripcion.VIGENTE));
    }
}
