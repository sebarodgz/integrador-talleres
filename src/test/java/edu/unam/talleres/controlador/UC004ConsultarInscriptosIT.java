package edu.unam.talleres.controlador;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Download;
import com.microsoft.playwright.Locator;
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class UC004ConsultarInscriptosIT {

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
    @UseCase(id = "UC-004", businessRules = {"BR-001", "BR-002", "BR-003"})
    void consultaLaPrimeraPaginaDeLosInscriptosVigentesDelTaller() {
        Taller taller = crearTaller("Programación", LocalDate.of(2026, 12, 20));
        crearInscripto(taller, "Juan Perez", "12345678");
        crearInscripto(taller, "Maria Gomez", "87654321");
        crearCancelado(taller, "Pedro Diaz", "11223344");

        page.navigate(baseUrl + "/talleres");

        assertThat(page.getByRole(AriaRole.HEADING,
                new Page.GetByRoleOptions().setName("Consultar inscriptos"))).isVisible();
        assertThat(page.getByLabel("Taller")).containsText("Programación");

        page.getByLabel("Taller").selectOption(taller.getId().toString());
        consultar();

        assertThat(page.getByRole(AriaRole.HEADING,
                new Page.GetByRoleOptions().setName("Consultar inscriptos"))).isVisible();
        assertThat(page.getByRole(AriaRole.TABLE)).isVisible();

        Locator filaJuan = page.getByRole(AriaRole.ROW)
                .filter(new Locator.FilterOptions().setHasText("Juan Perez"));
        assertThat(filaJuan).containsText("Programación");
        assertThat(filaJuan).containsText("12345678");

        Locator filaMaria = page.getByRole(AriaRole.ROW)
                .filter(new Locator.FilterOptions().setHasText("Maria Gomez"));
        assertThat(filaMaria).containsText("Programación");
        assertThat(filaMaria).containsText("87654321");

        assertThat(page.getByText("Pedro Diaz")).hasCount(0);
        assertEquals(2, inscripciones.countByTallerAndEstado(taller, EstadoInscripcion.VIGENTE),
                "La consulta no modifica los datos");
        assertEquals(1, inscripciones.countByTallerAndEstado(taller, EstadoInscripcion.CANCELADA));
    }

    @Test
    @UseCase(id = "UC-004", businessRules = {"BR-003", "BR-004"})
    void filtraPorRangoDeFechaYAbarcaLosTalleresCuandoNoSeEligeUno() {
        Taller marzo = crearTaller("Marzo", LocalDate.of(2026, 3, 10));
        Taller junio = crearTaller("Junio", LocalDate.of(2026, 6, 15));
        Taller septiembre = crearTaller("Septiembre", LocalDate.of(2026, 9, 20));
        crearInscripto(marzo, "Ana Marzo", "30000001");
        crearInscripto(junio, "Bruno Junio", "30000002");
        crearInscripto(septiembre, "Carla Septiembre", "30000003");

        page.navigate(baseUrl + "/talleres");
        page.getByLabel("Desde").fill("2026-03-10");
        page.getByLabel("Hasta").fill("2026-06-15");
        consultar();

        assertThat(page.getByRole(AriaRole.CELL,
                new Page.GetByRoleOptions().setName("Ana Marzo"))).isVisible();
        assertThat(page.getByRole(AriaRole.CELL,
                new Page.GetByRoleOptions().setName("Bruno Junio"))).isVisible();
        assertThat(page.getByText("Carla Septiembre")).hasCount(0);
    }

    @Test
    @UseCase(id = "UC-004", businessRules = {"BR-005"})
    void conservaLosFiltrosAlCambiarDePagina() {
        Taller taller = crearTaller("Programación", LocalDate.of(2026, 12, 20));
        for (int i = 1; i <= 12; i++) {
            crearInscripto(taller, "Inscripto " + i, String.format("400000%02d", i));
        }

        page.navigate(baseUrl + "/talleres");
        page.getByLabel("Taller").selectOption(taller.getId().toString());
        consultar();

        assertThat(page.getByText("Página 1 de 2")).isVisible();
        assertThat(page.getByText("Inscripto 11")).hasCount(0);

        page.getByRole(AriaRole.LINK,
                new Page.GetByRoleOptions().setName("Siguiente")).click();

        assertThat(page.getByText("Página 2 de 2")).isVisible();
        assertThat(page.getByText("Inscripto 11")).isVisible();
        assertThat(page.getByText("Inscripto 12")).isVisible();
        assertThat(page.getByLabel("Taller")).hasValue(taller.getId().toString());
    }

    @Test
    @UseCase(id = "UC-004", scenario = "A1: Rango de fechas inválido",
            businessRules = {"BR-004"})
    void avisaCuandoElRangoDeFechasEsInvalido() {
        Taller taller = crearTaller("Programación", LocalDate.of(2026, 12, 20));
        crearInscripto(taller, "Juan Perez", "12345678");

        page.navigate(baseUrl + "/talleres");
        page.getByLabel("Taller").selectOption(taller.getId().toString());
        page.getByLabel("Desde").fill("2026-12-20");
        page.getByLabel("Hasta").fill("2026-12-10");
        consultar();

        assertThat(page.getByText("El rango de fechas es inválido.")).isVisible();
        assertThat(page.getByLabel("Taller")).hasValue(taller.getId().toString());
        assertThat(page.getByLabel("Desde")).hasValue("2026-12-20");
        assertThat(page.getByLabel("Hasta")).hasValue("2026-12-10");
        assertThat(page.getByRole(AriaRole.TABLE)).hasCount(0);
        assertEquals(1, inscripciones.countByTallerAndEstado(taller, EstadoInscripcion.VIGENTE),
                "La consulta inválida no modifica los datos");
    }

    @Test
    @UseCase(id = "UC-004", scenario = "A2: Sin inscriptos para los filtros",
            businessRules = {"BR-001"})
    void avisaCuandoNoHayInscriptosParaLosFiltros() {
        Taller taller = crearTaller("Programación", LocalDate.of(2026, 12, 20));
        crearCancelado(taller, "Pedro Diaz", "11223344");

        page.navigate(baseUrl + "/talleres");
        page.getByLabel("Taller").selectOption(taller.getId().toString());
        consultar();

        assertThat(page.getByText(
                "No hay inscriptos vigentes para los filtros aplicados.")).isVisible();
        assertThat(page.getByRole(AriaRole.TABLE)).hasCount(0);
        assertThat(page.getByText("Pedro Diaz")).hasCount(0);
        assertEquals(0, inscripciones.countByTallerAndEstado(taller, EstadoInscripcion.VIGENTE));
        assertEquals(1, inscripciones.countByTallerAndEstado(taller, EstadoInscripcion.CANCELADA));
    }

    @Test
    @UseCase(id = "UC-004", scenario = "A3: El bedel abandona la consulta")
    void abandonaLaConsultaSinModificarNada() {
        Taller taller = crearTaller("Programación", LocalDate.of(2026, 12, 20));
        crearInscripto(taller, "Juan Perez", "12345678");

        page.navigate(baseUrl + "/talleres");
        assertThat(page.getByLabel("Taller")).containsText("Programación");

        menu().getByRole(AriaRole.LINK,
                new Locator.GetByRoleOptions().setName("Inicio").setExact(true)).click();

        assertThat(page.getByRole(AriaRole.HEADING,
                new Page.GetByRoleOptions().setName("Inscripción a talleres"))).isVisible();
        assertEquals(1, inscripciones.countByTallerAndEstado(taller, EstadoInscripcion.VIGENTE));
    }

    @Test
    @UseCase(id = "UC-004", scenario = "A4: El bedel descarga el listado en CSV",
            businessRules = {"BR-006"})
    void descargaTodosLosInscriptosFiltradosEnCsvSinModificarLosDatos() throws IOException {
        Taller taller = crearTaller("Programación", LocalDate.of(2026, 12, 20));
        for (int i = 1; i <= 12; i++) {
            crearInscripto(taller, "Inscripto " + i, String.format("500000%02d", i));
        }
        crearCancelado(taller, "Pedro Diaz", "11223344");
        Taller otro = crearTaller("Robótica", LocalDate.of(2026, 12, 21));
        crearInscripto(otro, "Otro Taller", "99999999");

        page.navigate(baseUrl + "/talleres");
        page.getByLabel("Taller").selectOption(taller.getId().toString());
        consultar();

        Download descarga = page.waitForDownload(() -> page.getByRole(AriaRole.LINK,
                new Page.GetByRoleOptions().setName("Descargar CSV")).click());

        assertEquals("inscriptos.csv", descarga.suggestedFilename());
        String csv = leer(descarga);
        assertTrue(csv.startsWith("Taller,Nombre,Documento"), "Mismas columnas del listado");
        for (int i = 1; i <= 12; i++) {
            assertTrue(csv.contains("\"Inscripto " + i + "\""),
                    "Incluye los inscriptos fuera de la página visible");
        }
        assertFalse(csv.contains("Pedro Diaz"), "Excluye los cancelados");
        assertFalse(csv.contains("Otro Taller"), "Aplica el filtro por taller");
        assertEquals(12, inscripciones.countByTallerAndEstado(taller, EstadoInscripcion.VIGENTE),
                "La descarga no modifica los datos");
    }

    private void consultar() {
        page.getByRole(AriaRole.BUTTON,
                new Page.GetByRoleOptions().setName("Consultar").setExact(true)).click();
    }

    private Locator menu() {
        return page.getByRole(AriaRole.NAVIGATION,
                new Page.GetByRoleOptions().setName("Menú principal"));
    }

    private String leer(Download descarga) throws IOException {
        try (InputStream entrada = descarga.createReadStream()) {
            return new String(entrada.readAllBytes(), StandardCharsets.UTF_8);
        }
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
}
