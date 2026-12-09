package edu.unam.talleres.controlador;

import java.time.LocalDate;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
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

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class UC007ConsultarLosTalleresDeUnParticipanteIT {

    private static final String MENSAJE_DOCUMENTO_OBLIGATORIO = "El documento es obligatorio.";
    private static final String MENSAJE_DOCUMENTO_INVALIDO =
            "El documento no puede superar los 9 caracteres.";
    private static final String MENSAJE_PARTICIPANTE_INEXISTENTE =
            "No hay un participante registrado con ese documento.";
    private static final String MENSAJE_SIN_INSCRIPCIONES =
            "El participante no registra inscripciones.";

    @LocalServerPort
    private int puerto;

    @Autowired
    private ParticipanteRepository participantes;

    @Autowired
    private TallerRepository talleres;

    @Autowired
    private InscripcionRepository inscripciones;

    private Playwright playwright;

    private Browser navegador;

    private BrowserContext contexto;

    private Page pagina;

    private String urlBase;

    @BeforeEach
    void abrirElNavegador() {
        inscripciones.deleteAll();
        participantes.deleteAll();
        talleres.deleteAll();
        urlBase = "http://localhost:" + puerto;
        playwright = Playwright.create();
        navegador = playwright.chromium().launch(new BrowserType.LaunchOptions().setHeadless(true));
        contexto = navegador.newContext();
        pagina = contexto.newPage();
    }

    @AfterEach
    void cerrarElNavegador() {
        if (contexto != null) {
            contexto.close();
        }
        if (navegador != null) {
            navegador.close();
        }
        if (playwright != null) {
            playwright.close();
        }
    }

    @Test
    @UseCase(id = "UC-007", businessRules = {"BR-002", "BR-003", "BR-004", "BR-005", "BR-006"})
    void consultaElNombreYLasInscripcionesDelParticipanteConTallerFechaYEstado() {
        Participante juan = participante("Juan Perez", "12345678");
        Taller programacion = crearTaller("Programación", LocalDate.of(2026, 12, 20));
        Taller robotica = crearTaller("Robótica", LocalDate.of(2026, 12, 20));
        Taller baseDeDatos = crearTaller("Base de datos", LocalDate.of(2026, 6, 15));
        inscribir(programacion, juan);
        cancelar(robotica, juan);
        inscribir(baseDeDatos, juan);
        // Otro participante con inscripciones no debe aparecer en la consulta.
        Participante maria = participante("Maria Gomez", "87654321");
        inscribir(crearTaller("Fotografía", LocalDate.of(2026, 1, 10)), maria);

        // Step 1: la consulta se abre desde el menú principal.
        pagina.navigate(urlBase + "/");
        menu().getByRole(AriaRole.LINK,
                new Locator.GetByRoleOptions()
                        .setName("Consultar los talleres de un participante"))
                .click();

        assertThat(pagina.getByRole(AriaRole.HEADING,
                new Page.GetByRoleOptions().setName("Consultar los talleres de un participante")))
                .isVisible();
        assertThat(pagina.getByLabel("Documento")).isVisible();

        // Step 3: el bedel ingresa el documento y confirma la consulta.
        pagina.getByLabel("Documento").fill("12345678");
        consultar();

        // Step 5: se muestra el nombre y el listado de inscripciones.
        assertThat(pagina.getByRole(AriaRole.HEADING,
                new Page.GetByRoleOptions().setName("Juan Perez"))).isVisible();
        assertThat(pagina.getByRole(AriaRole.TABLE)).isVisible();

        Locator filas = pagina.getByRole(AriaRole.ROW);
        assertThat(filas).hasCount(4);

        // Encabezados del listado: taller, fecha de inicio y estado de la inscripción.
        Locator encabezado = filas.nth(0);
        assertThat(encabezado).containsText("Taller");
        assertThat(encabezado).containsText("Fecha de inicio");
        assertThat(encabezado).containsText("Estado de la inscripción");

        // BR-005: más reciente primero; ante fechas iguales, por nombre del taller.
        // BR-004: la inscripción cancelada se muestra como constancia.
        Locator primera = filas.nth(1).getByRole(AriaRole.CELL);
        assertThat(primera.nth(0)).hasText("Programación");
        assertThat(primera.nth(1)).hasText("20/12/2026");
        assertThat(primera.nth(2)).hasText("Vigente");

        Locator segunda = filas.nth(2).getByRole(AriaRole.CELL);
        assertThat(segunda.nth(0)).hasText("Robótica");
        assertThat(segunda.nth(1)).hasText("20/12/2026");
        assertThat(segunda.nth(2)).hasText("Cancelada");

        Locator tercera = filas.nth(3).getByRole(AriaRole.CELL);
        assertThat(tercera.nth(0)).hasText("Base de datos");
        assertThat(tercera.nth(1)).hasText("15/06/2026");
        assertThat(tercera.nth(2)).hasText("Vigente");

        assertThat(pagina.getByText("Maria Gomez")).hasCount(0);
        assertThat(pagina.getByText("Fotografía")).hasCount(0);

        // BR-006: la consulta no modifica los datos.
        assertEquals(4L, inscripciones.count(), "La consulta no crea ni elimina inscripciones");
        assertEquals(1, inscripciones.countByTallerAndEstado(robotica,
                EstadoInscripcion.CANCELADA), "La cancelada se conserva como constancia");
        assertEquals(4L, talleres.count(), "La consulta no modifica los talleres");
        assertEquals(2L, participantes.count(), "La consulta no modifica los participantes");
    }

    @Test
    @UseCase(id = "UC-007", businessRules = {"BR-002", "BR-003"})
    void avisaCuandoElParticipanteNoRegistraInscripciones() {
        participante("Ana Gomez", "87654321");

        pagina.navigate(urlBase + "/participantes");
        pagina.getByLabel("Documento").fill("87654321");
        consultar();

        assertThat(pagina.getByRole(AriaRole.HEADING,
                new Page.GetByRoleOptions().setName("Ana Gomez"))).isVisible();
        assertThat(pagina.getByText(MENSAJE_SIN_INSCRIPCIONES)).isVisible();
        assertThat(pagina.getByRole(AriaRole.TABLE)).hasCount(0);

        assertEquals(0L, inscripciones.count(), "La consulta no crea inscripciones");
        assertEquals(1L, participantes.count(), "La consulta no modifica los participantes");
    }

    @Test
    @UseCase(id = "UC-007", scenario = "A1: Datos faltantes o inválidos",
            businessRules = {"BR-001"})
    void rechazaElDocumentoFaltanteYElInvalidoSinPerderLoIngresadoYContinua() {
        participante("Juan Perez", "12345678");
        Taller taller = crearTaller("Programación", LocalDate.of(2026, 12, 20));
        inscribir(taller, participantes.findByDocumento("12345678").orElseThrow());

        pagina.navigate(urlBase + "/participantes");
        consultar();

        assertThat(pagina.getByText(MENSAJE_DOCUMENTO_OBLIGATORIO)).isVisible();
        assertThat(pagina.getByLabel("Documento")).hasValue("");
        assertThat(pagina.getByRole(AriaRole.TABLE)).hasCount(0);
        assertThat(pagina.getByText("Juan Perez")).hasCount(0);

        // El documento ingresado se conserva para corregirlo y continuar en el step 3.
        pagina.getByLabel("Documento").fill("1234567890");
        consultar();

        assertThat(pagina.getByText(MENSAJE_DOCUMENTO_INVALIDO)).isVisible();
        assertThat(pagina.getByLabel("Documento")).hasValue("1234567890");
        assertThat(pagina.getByRole(AriaRole.TABLE)).hasCount(0);
        assertThat(pagina.getByText("Juan Perez")).hasCount(0);

        pagina.getByLabel("Documento").fill("12345678");
        consultar();

        assertThat(pagina.getByRole(AriaRole.HEADING,
                new Page.GetByRoleOptions().setName("Juan Perez"))).isVisible();
        assertThat(pagina.getByRole(AriaRole.TABLE)).isVisible();

        assertEquals(1L, inscripciones.count(), "La consulta inválida no modifica los datos");
        assertEquals(1L, participantes.count(), "La consulta inválida no modifica los datos");
    }

    @Test
    @UseCase(id = "UC-007", scenario = "A2: Participante no registrado",
            businessRules = {"BR-002"})
    void avisaCuandoNoHayUnParticipanteRegistradoConEseDocumento() {
        participante("Juan Perez", "12345678");

        pagina.navigate(urlBase + "/participantes");
        pagina.getByLabel("Documento").fill("99999999");
        consultar();

        assertThat(pagina.getByText(MENSAJE_PARTICIPANTE_INEXISTENTE)).isVisible();
        assertThat(pagina.getByLabel("Documento")).hasValue("99999999");
        assertThat(pagina.getByRole(AriaRole.TABLE)).hasCount(0);
        assertThat(pagina.getByText("Juan Perez")).hasCount(0);

        assertEquals(1L, participantes.count(), "La consulta no modifica los participantes");
    }

    @Test
    @UseCase(id = "UC-007", scenario = "A3: El bedel abandona la consulta",
            businessRules = {"BR-006"})
    void descartaLaConsultaCuandoElBedelAbandonaElFormulario() {
        Participante juan = participante("Juan Perez", "12345678");
        Taller taller = crearTaller("Programación", LocalDate.of(2026, 12, 20));
        inscribir(taller, juan);

        pagina.navigate(urlBase + "/participantes");
        pagina.getByLabel("Documento").fill("12345678");

        menu().getByRole(AriaRole.LINK,
                new Locator.GetByRoleOptions().setName("Inicio").setExact(true)).click();

        assertThat(pagina.getByRole(AriaRole.HEADING,
                new Page.GetByRoleOptions().setName("Inscripción a talleres"))).isVisible();
        assertThat(pagina.getByText("Juan Perez")).hasCount(0);

        assertEquals(1, inscripciones.countByTallerAndEstado(taller, EstadoInscripcion.VIGENTE),
                "La inscripción conserva su estado");
        assertEquals(1L, inscripciones.count(), "La consulta abandonada no modifica los datos");
        assertEquals(1L, participantes.count(), "La consulta abandonada no modifica los datos");
    }

    private void consultar() {
        pagina.getByRole(AriaRole.BUTTON,
                new Page.GetByRoleOptions().setName("Consultar").setExact(true)).click();
    }

    private Locator menu() {
        return pagina.getByRole(AriaRole.NAVIGATION,
                new Page.GetByRoleOptions().setName("Menú principal"));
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
}
