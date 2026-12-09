package edu.unam.talleres.controlador;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.regex.Pattern;

import edu.unam.talleres.RelojTestConfig;
import org.springframework.context.annotation.Import;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.AriaRole;
import edu.unam.talleres.UseCase;
import edu.unam.talleres.modelo.ConflictoDeConcurrenciaException;
import edu.unam.talleres.modelo.EstadoInscripcion;
import edu.unam.talleres.modelo.Inscripcion;
import edu.unam.talleres.servicio.InscripcionService;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(RelojTestConfig.class)
class UC002InscribirUnParticipanteIT {

    private static final DateTimeFormatter FORMATO_FECHA =
            DateTimeFormatter.ofPattern("dd/MM/uuuu");

    private static Playwright playwright;
    private static Browser navegador;

    @LocalServerPort
    private int puerto;

    @Autowired
    private JdbcTemplate jdbc;

    @MockitoSpyBean(name = "relojDePrueba")
    private Clock clock;

    @MockitoSpyBean
    private InscripcionService inscripciones;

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
    void abrirLaPantallaDeInscripcion() {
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
    @UseCase(id = "UC-002")
    void debeMostrarElFormularioConLosTalleresAbiertos() {
        crearTallerPorLaPantalla("Programación", "20");
        sembrarTaller("Vencido", "20", LocalDate.now(clock).minusDays(1));
        sembrarTallerCerrado("Cerrado", "20", LocalDate.now(clock).plusDays(10));
        irAInscribir();

        assertThat(pagina.getByRole(AriaRole.HEADING,
                new Page.GetByRoleOptions().setName("Inscribir un participante"))).isVisible();
        assertThat(pagina.getByLabel("Taller")).isVisible();
        assertThat(pagina.getByLabel("Nombre")).isVisible();
        assertThat(pagina.getByLabel("Documento")).isVisible();
        assertThat(pagina.getByRole(AriaRole.BUTTON,
                new Page.GetByRoleOptions().setName("Inscribir"))).isVisible();
        // BR-005: solo se ofrecen los talleres con inscripción abierta.
        assertEquals(1, pagina.getByLabel("Taller").locator("option").count(),
                "Solo se ofrece el taller con inscripción abierta");
        assertThat(pagina.getByLabel("Taller")).hasValue(String.valueOf(idDelTaller("Programación")));
    }

    @Test
    @UseCase(id = "UC-002", businessRules = {"BR-001", "BR-002", "BR-003", "BR-004"})
    void debeInscribirAlParticipanteYMostrarLaConfirmacion() {
        crearTallerPorLaPantalla("Programación", "20");
        irAInscribir();

        inscribirA("Juan Perez", "12345678");

        // El mensaje de confirmación viaja en la sesión: Tomcat agrega ;jsessionid
        // a la redirección cuando el navegador todavía no tiene la cookie.
        assertThat(pagina).hasURL(Pattern.compile(
                url("/inscripciones/nueva") + "(;jsessionid=[0-9A-Fa-f]+)?"));
        assertThat(pagina.getByText("Participante inscripto.")).isVisible();
        assertThat(pagina.getByLabel("Nombre")).hasValue("");
        assertThat(pagina.getByLabel("Documento")).hasValue("");

        assertEquals(1, contarInscripciones());
        assertEquals("Juan Perez", jdbc.queryForObject(
                "select p.nombre from inscripcion i join participante p on p.id = i.participante_id",
                String.class));
        assertEquals("12345678", jdbc.queryForObject(
                "select p.documento from inscripcion i join participante p on p.id = i.participante_id",
                String.class));
        assertEquals(EstadoInscripcion.VIGENTE.name(),
                jdbc.queryForObject("select estado from inscripcion", String.class));
    }

    @Test
    @UseCase(id = "UC-002", scenario = "A1: Datos faltantes o inválidos",
            businessRules = {"BR-001"})
    void debeMostrarElErrorSinPerderLosDatosYContinuarLaInscripcion() {
        crearTallerPorLaPantalla("Programación", "20");
        irAInscribir();

        pagina.getByLabel("Nombre").fill("");
        pagina.getByLabel("Documento").fill("12345678");
        confirmarLaInscripcion();

        assertThat(pagina.getByText("El nombre es obligatorio.")).isVisible();
        assertThat(pagina.getByLabel("Documento")).hasValue("12345678");
        assertEquals(0, contarInscripciones(), "No se crea ninguna inscripción");

        pagina.getByLabel("Nombre").fill("Juan Perez");
        pagina.getByLabel("Documento").fill("");
        confirmarLaInscripcion();

        assertThat(pagina.getByText("El documento es obligatorio.")).isVisible();
        assertThat(pagina.getByLabel("Nombre")).hasValue("Juan Perez");
        assertEquals(0, contarInscripciones(), "No se crea ninguna inscripción");

        pagina.getByLabel("Documento").fill("12345678");
        confirmarLaInscripcion();

        assertThat(pagina.getByText("Participante inscripto.")).isVisible();
        assertEquals(1, contarInscripciones());
    }

    @Test
    @UseCase(id = "UC-002", scenario = "A2: No hay talleres con inscripción abierta",
            businessRules = {"BR-005"})
    void debeAvisarCuandoNoHayTalleresConInscripcionAbierta() {
        // Los talleres existen, pero ninguno tiene la inscripción abierta.
        sembrarTaller("Vencido", "20", LocalDate.now(clock).minusDays(1));
        sembrarTallerCerrado("Cerrado", "20", LocalDate.now(clock).plusDays(10));
        irAInscribir();

        assertThat(pagina.getByText(
                "No hay talleres con inscripción abierta.")).isVisible();
        assertEquals(0, pagina.getByLabel("Taller").locator("option").count(),
                "No se ofrecen talleres");
        assertEquals(0, contarInscripciones(), "No se crea ninguna inscripción");
    }

    @Test
    @UseCase(id = "UC-002", scenario = "A3: Cupo completo",
            businessRules = {"BR-002"})
    void debeAvisarCuandoElCupoEstaCompleto() {
        crearTallerPorLaPantalla("Programación", "1");
        irAInscribir();
        inscribirA("Ana Gomez", "11111111");
        assertThat(pagina.getByText("Participante inscripto.")).isVisible();

        irAInscribir();
        inscribirA("Juan Perez", "12345678");

        assertThat(pagina.getByText("El taller ya no tiene lugar.")).isVisible();
        assertThat(pagina.getByLabel("Nombre")).hasValue("Juan Perez");
        assertEquals(1, contarInscripciones(), "No se crea ninguna inscripción");
        assertEquals(1, contarVigentes(idDelTaller("Programación")));
    }

    @Test
    @UseCase(id = "UC-002", scenario = "A4: Documento ya inscripto",
            businessRules = {"BR-003"})
    void debeAvisarCuandoElDocumentoYaEstaInscripto() {
        crearTallerPorLaPantalla("Programación", "5");
        irAInscribir();
        inscribirA("Juan Perez", "12345678");
        assertThat(pagina.getByText("Participante inscripto.")).isVisible();

        irAInscribir();
        inscribirA("Juan Perez", "12345678");

        assertThat(pagina.getByText("La persona ya está inscripta en el taller.")).isVisible();
        assertEquals(1, contarInscripciones(), "No se crea una segunda inscripción");
    }

    @Test
    @UseCase(id = "UC-002", scenario = "A5: La inscripción del taller ya no está abierta",
            businessRules = {"BR-005"})
    void debeAvisarCuandoLaInscripcionDelTallerYaEstaCerrada() {
        // El taller se ofrece abierto al elegirlo; la fecha límite vence antes de
        // confirmar, que es justo el disparador de A5.
        long tallerId = sembrarTaller("Programación", "20", LocalDate.now(clock));
        irAInscribir();
        pagina.getByLabel("Taller").selectOption(String.valueOf(tallerId));
        pagina.getByLabel("Nombre").fill("Juan Perez");
        pagina.getByLabel("Documento").fill("12345678");

        // Simula que transcurrió un día desde que el bedel eligió el taller.
        org.mockito.Mockito.doReturn(clock.instant().plusSeconds(86400))
                .when(clock).instant();

        confirmarLaInscripcion();

        assertThat(pagina.getByText(
                "La inscripción del taller ya está cerrada.")).isVisible();
        assertThat(pagina.getByLabel("Nombre")).hasValue("Juan Perez");
        assertEquals(0, contarInscripciones(), "No se crea ninguna inscripción");
    }

    @Test
    @UseCase(id = "UC-002", scenario = "A6: El taller cambió durante la confirmación",
            businessRules = {"BR-001"})
    void debeAvisarCuandoElTallerCambioDuranteLaConfirmacion() {
        crearTallerPorLaPantalla("Programación", "20");
        irAInscribir();

        doThrow(new ConflictoDeConcurrenciaException(
        "El taller cambió y la inscripción no quedó hecha."))
        .when(inscripciones).inscribir(anyLong(), anyString(), anyString());
        
        inscribirA("Juan Perez", "12345678");

        assertThat(pagina.getByText(
                "El taller cambió y la inscripción no quedó hecha.")).isVisible();
        assertEquals(0, contarInscripciones(), "No se crea ninguna inscripción");
    }

    @Test
    @UseCase(id = "UC-002", scenario = "A7: El bedel abandona la inscripción")
    void debeDescartarLosDatosCuandoElBedelAbandonaLaInscripcion() {
        crearTallerPorLaPantalla("Programación", "20");
        irAInscribir();
        pagina.getByLabel("Nombre").fill("Juan Perez");
        pagina.getByLabel("Documento").fill("12345678");

        menu().getByRole(AriaRole.LINK,
                new Locator.GetByRoleOptions().setName("Inicio")).click();
        assertThat(pagina.getByRole(AriaRole.HEADING,
                new Page.GetByRoleOptions().setName("Inscripción a talleres"))).isVisible();

        menu().getByRole(AriaRole.LINK,
                new Locator.GetByRoleOptions().setName("Inscribir un participante")).click();

        assertThat(pagina.getByLabel("Nombre")).hasValue("");
        assertThat(pagina.getByLabel("Documento")).hasValue("");
        assertEquals(0, contarInscripciones(), "No se crea ninguna inscripción");
    }

    private void crearTallerPorLaPantalla(String nombre, String cupo) {
        pagina.navigate(url("/talleres/nuevo"));
        LocalDate fechaInicio = LocalDate.now(clock).plusDays(10);
        pagina.getByLabel("Nombre").fill(nombre);
        pagina.getByLabel("Fecha de inicio").fill(fechaInicio.format(FORMATO_FECHA));
        pagina.getByLabel("Fecha límite de inscripción")
                .fill(fechaInicio.minusDays(1).format(FORMATO_FECHA));
        pagina.getByLabel("Cupo").fill(cupo);
        pagina.getByRole(AriaRole.BUTTON,
                new Page.GetByRoleOptions().setName("Dar de alta")).click();
        assertThat(pagina.getByText("Taller dado de alta.")).isVisible();
    }

    private long sembrarTaller(String nombre, String cupo, LocalDate fechaLimiteInscripcion) {
        jdbc.update("insert into taller (nombre, fecha, fecha_limite_inscripcion, cupo, version) "
                        + "values (?, ?, ?, ?, 0)",
                nombre, fechaLimiteInscripcion.plusDays(10), fechaLimiteInscripcion,
                Integer.parseInt(cupo));
        return idDelTaller(nombre);
    }

    private long sembrarTallerCerrado(String nombre, String cupo, LocalDate fechaLimiteInscripcion) {
        long tallerId = sembrarTaller(nombre, cupo, fechaLimiteInscripcion);
        jdbc.update("update taller set inscripciones_cerradas = true where id = ?", tallerId);
        return tallerId;
    }

    private void irAInscribir() {
        pagina.navigate(url("/inscripciones/nueva"));
    }

    private void inscribirA(String nombre, String documento) {
        pagina.getByLabel("Nombre").fill(nombre);
        pagina.getByLabel("Documento").fill(documento);
        confirmarLaInscripcion();
    }

    private void confirmarLaInscripcion() {
        pagina.getByRole(AriaRole.BUTTON,
                new Page.GetByRoleOptions().setName("Inscribir")).click();
    }

    private Locator menu() {
        return pagina.getByRole(AriaRole.NAVIGATION,
                new Page.GetByRoleOptions().setName("Menú principal"));
    }

    private String url(String ruta) {
        return "http://localhost:" + puerto + ruta;
    }

    private long idDelTaller(String nombre) {
        Long id = jdbc.queryForObject("select id from taller where nombre = ?", Long.class, nombre);
        return id == null ? 0 : id;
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
