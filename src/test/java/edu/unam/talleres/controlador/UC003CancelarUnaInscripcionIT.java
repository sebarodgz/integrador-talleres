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
import edu.unam.talleres.modelo.Participante;
import edu.unam.talleres.modelo.Taller;
import edu.unam.talleres.repositorio.InscripcionRepository;
import edu.unam.talleres.repositorio.ParticipanteRepository;
import edu.unam.talleres.repositorio.TallerRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class UC003CancelarUnaInscripcionIT {

    @LocalServerPort
    private int port;

    @Autowired
    private TallerRepository talleres;

    @Autowired
    private InscripcionRepository inscripciones;

    @Autowired
    private ParticipanteRepository participantes;

    private Playwright playwright;

    private Browser browser;

    private BrowserContext context;

    private Page page;

    private String baseUrl;

    @BeforeEach
    void prepararNavegador() {
        inscripciones.deleteAll();
        participantes.deleteAll();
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
    @UseCase(id = "UC-003", businessRules = {"BR-001", "BR-002", "BR-003"})
    void cancelaUnaInscripcionVigente() {
        Taller taller = talleres.save(new Taller(
                "Programación",
                LocalDate.of(2026, 12, 20),
                LocalDate.of(2026, 12, 10),
                5,
                LocalDate.of(2026, 12, 1)));
        
        Inscripcion inscripcion = inscripciones.save(
                new Inscripcion(taller, participantes.save(
                        new Participante("Juan Perez", "12345678"))));

        page.navigate(baseUrl + "/inscripciones/cancelar");

        assertThat(page.getByRole(AriaRole.HEADING,
                new Page.GetByRoleOptions().setName("Cancelar una inscripción"))).isVisible();
        assertThat(page.getByLabel("Inscripción"))
                .containsText("Programación - Juan Perez - 12345678");

        page.getByLabel("Inscripción").selectOption(inscripcion.getId().toString());
        page.getByRole(AriaRole.BUTTON,
                new Page.GetByRoleOptions().setName("Cancelar").setExact(true)).click();

        assertThat(page.getByText("Inscripción cancelada.")).isVisible();
        assertEquals(0, inscripciones.countByTallerAndEstado(taller, EstadoInscripcion.VIGENTE));
        assertEquals(1, inscripciones.countByTallerAndEstado(taller, EstadoInscripcion.CANCELADA));
        assertTrue(inscripciones.findById(inscripcion.getId()).isPresent());
    }

    @Test
    @UseCase(id = "UC-003", scenario = "A1: La inscripción ya no está vigente",
            businessRules = {"BR-001"})
    void avisaCuandoLaInscripcionYaNoEstaVigente() {
        Taller taller = talleres.save(new Taller(
                "Programación",
                LocalDate.of(2026, 12, 20),
                LocalDate.of(2026, 12, 10),
                5,
                LocalDate.of(2026, 12, 1)));
        
        Inscripcion inscripcion = inscripciones.save(
                new Inscripcion(taller, participantes.save(
                        new Participante("Juan Perez", "12345678"))));

        page.navigate(baseUrl + "/inscripciones/cancelar");
        page.getByLabel("Inscripción").selectOption(inscripcion.getId().toString());

        inscripcion.cancelar();
        inscripciones.save(inscripcion);

        page.getByRole(AriaRole.BUTTON,
                new Page.GetByRoleOptions().setName("Cancelar").setExact(true)).click();

        assertThat(page.getByText("La inscripción ya no está vigente.")).isVisible();
        assertEquals(0, inscripciones.countByTallerAndEstado(taller, EstadoInscripcion.VIGENTE));
        assertEquals(1, inscripciones.countByTallerAndEstado(taller, EstadoInscripcion.CANCELADA));
    }

    @Test
    @UseCase(id = "UC-003", scenario = "A2: El bedel abandona la cancelación")
    void abandonaLaCancelacionSinCambiarElEstado() {
        Taller taller = talleres.save(new Taller(
                "Programación",
                LocalDate.of(2026, 12, 20),
                LocalDate.of(2026, 12, 10),
                5,
                LocalDate.of(2026, 12, 1)));
        
                Inscripcion inscripcion = inscripciones.save(
                new Inscripcion(taller, participantes.save(
                        new Participante("Juan Perez", "12345678"))));

        page.navigate(baseUrl + "/inscripciones/cancelar");
        assertThat(page.getByLabel("Inscripción")).containsText("Juan Perez");

        page.getByRole(AriaRole.LINK,
                new Page.GetByRoleOptions().setName("Inicio").setExact(true)).click();

        assertThat(page.getByRole(AriaRole.HEADING,
                new Page.GetByRoleOptions().setName("Inscripción a talleres"))).isVisible();
        assertEquals(1, inscripciones.countByTallerAndEstado(taller, EstadoInscripcion.VIGENTE));
        assertEquals(0, inscripciones.countByTallerAndEstado(taller, EstadoInscripcion.CANCELADA));
    }
}
