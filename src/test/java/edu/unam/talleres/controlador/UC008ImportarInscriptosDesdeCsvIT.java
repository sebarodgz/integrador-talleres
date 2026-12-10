package edu.unam.talleres.controlador;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;

import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import com.microsoft.playwright.options.AriaRole;
import com.microsoft.playwright.options.SelectOption;
import edu.unam.talleres.RelojTestConfig;
import edu.unam.talleres.UseCase;
import edu.unam.talleres.modelo.EstadoInscripcion;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(RelojTestConfig.class)
class UC008ImportarInscriptosDesdeCsvIT {

    private static final String MENSAJE_SIN_TALLERES =
            "No hay talleres con inscripción abierta para importar inscriptos.";
    private static final String MENSAJE_TALLER_CERRADO = "El taller ya no admite inscripciones.";
    private static final String MENSAJE_ARCHIVO_SIN_FILAS =
            "El archivo no contiene filas de datos.";
    private static final String MENSAJE_ARCHIVO_SIN_COLUMNAS =
            "El archivo no contiene las columnas requeridas de nombre y documento.";
    private static final String MENSAJE_IMPORTACION = "Importación completada.";

    private static Playwright playwright;
    private static Browser navegador;

    @LocalServerPort
    private int puerto;

    @Autowired
    private JdbcTemplate jdbc;

    @MockitoSpyBean(name = "relojDePrueba")
    private Clock clock;

    @TempDir
    private Path directorioArchivos;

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
    void abrirLaPantallaDeImportacion() {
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
    @UseCase(id = "UC-008", businessRules = {"BR-001", "BR-002", "BR-003", "BR-007", "BR-008"})
    void muestraLosTalleresAbiertosYElResultadoDeLaImportacion() {
        crearTaller("Programación", 5);
        crearTallerVencido("Vencido", 20);
        crearTallerCerrado("Cerrado", 20);

        irAImportar();

        assertThat(pagina.getByRole(AriaRole.HEADING,
                new Page.GetByRoleOptions().setName("Importar inscriptos desde CSV"))).isVisible();
        assertThat(pagina.getByLabel("Taller")).isVisible();
        assertThat(pagina.getByLabel("Archivo CSV")).isVisible();
        assertThat(pagina.getByRole(AriaRole.BUTTON,
                new Page.GetByRoleOptions().setName("Importar"))).isVisible();
        // BR-001: solo se ofrecen los talleres con la inscripción abierta.
        assertThat(pagina.getByLabel("Taller").locator("option")).hasCount(1);

        importar("Programación", archivoCsv("inscriptos.csv",
                "nombre,documento,observaciones",
                "Juan Perez,12345678,primera fila",
                "Ana Gomez,87654321,"));

        assertThat(pagina.getByText(MENSAJE_IMPORTACION)).isVisible();
        assertThat(pagina.getByRole(AriaRole.HEADING,
                new Page.GetByRoleOptions().setName("Resultado de la importación"))).isVisible();
        assertThat(pagina.getByText("2 personas inscriptas.")).isVisible();
        assertThat(pagina.getByRole(AriaRole.TABLE)).hasCount(0);

        long tallerId = idDelTaller("Programación");
        assertEquals(2, contarInscripciones());
        assertEquals(2, contarVigentes(tallerId));
        assertEquals(2, contarParticipantes());
        assertEquals("Juan Perez", jdbc.queryForObject(
                "select nombre from participante where documento = ?", String.class, "12345678"));
        assertEquals("Ana Gomez", jdbc.queryForObject(
                "select nombre from participante where documento = ?", String.class, "87654321"));
    }

    @Test
    @UseCase(id = "UC-008", businessRules = {"BR-002"})
    void importaLaExportacionDeGoogleFormsIgnorandoLasColumnasAdicionales() {
        crearTaller("Programación", 5);
        irAImportar();

        importar("Programación", archivoCsv("google-forms.csv",
                "Marca temporal,Nombre y apellido,DNI,Comentarios",
                "2026-12-01 10:00:00,Juan Perez,12345678,sin comentarios"));

        assertThat(pagina.getByText(MENSAJE_IMPORTACION)).isVisible();
        assertThat(pagina.getByText("1 personas inscriptas.")).isVisible();
        assertEquals(1, contarVigentes(idDelTaller("Programación")));
        assertEquals("Juan Perez", jdbc.queryForObject(
                "select nombre from participante where documento = ?", String.class, "12345678"));
    }

    @Test
    @UseCase(id = "UC-008", scenario = "A1: No hay talleres con inscripción abierta",
            businessRules = {"BR-001"})
    void avisaCuandoNoHayTalleresConInscripcionAbierta() {
        crearTallerVencido("Vencido", 20);
        crearTallerCerrado("Cerrado", 20);

        irAImportar();

        assertThat(pagina.getByText(MENSAJE_SIN_TALLERES)).isVisible();
        assertThat(pagina.getByLabel("Archivo CSV")).hasCount(0);
        assertThat(pagina.getByRole(AriaRole.BUTTON,
                new Page.GetByRoleOptions().setName("Importar"))).hasCount(0);
        assertEquals(0, contarInscripciones());
    }

    @Test
    @UseCase(id = "UC-008", scenario = "A2: El bedel abandona la importación")
    void descartaLaImportacionCuandoElBedelAbandona() {
        crearTaller("Programación", 5);
        irAImportar();

        pagina.getByLabel("Taller").selectOption(new SelectOption().setLabel("Programación"));
        pagina.getByLabel("Archivo CSV")
                .setInputFiles(archivoCsv("inscriptos.csv", "nombre,documento", "Juan Perez,12345678"));

        menu().getByRole(AriaRole.LINK,
                new Locator.GetByRoleOptions().setName("Inicio").setExact(true)).click();

        assertThat(pagina.getByRole(AriaRole.HEADING,
                new Page.GetByRoleOptions().setName("Inscripción a talleres"))).isVisible();
        assertEquals(0, contarInscripciones(), "La importación abandonada no registra inscripciones");

        irAImportar();
        assertThat(pagina.getByText("Resultado de la importación")).hasCount(0);
        assertThat(pagina.getByText("personas inscriptas.")).hasCount(0);
        assertEquals(0, contarParticipantes(), "La importación abandonada no crea participantes");
    }

    @Test
    @UseCase(id = "UC-008", scenario = "A3: La inscripción del taller no está abierta",
            businessRules = {"BR-001", "BR-003"})
    void avisaCuandoLaInscripcionDelTallerYaNoEstaAbierta() {
        long tallerId = sembrarTallerConFechaLimite("Programación", 20, LocalDate.now(clock));
        irAImportar();

        pagina.getByLabel("Taller").selectOption(String.valueOf(tallerId));
        pagina.getByLabel("Archivo CSV")
                .setInputFiles(archivoCsv("inscriptos.csv", "nombre,documento", "Juan Perez,12345678"));

        // Simula que transcurrió un día entre la elección del taller y la confirmación.
        org.mockito.Mockito.doReturn(clock.instant().plusSeconds(86400))
                .when(clock).instant();

        confirmarLaImportacion();

        assertThat(pagina.getByText(MENSAJE_TALLER_CERRADO)).isVisible();
        assertEquals(0, contarInscripciones(), "No se registra ninguna inscripción");
    }

    @Test
    @UseCase(id = "UC-008", scenario = "A4: Archivo inválido", businessRules = {"BR-002"})
    void rechazaElArchivoInvalidoYPermiteSeleccionarOtro() {
        crearTaller("Programación", 5);
        irAImportar();

        importar("Programación", archivoCsv("solo-encabezados.csv", "nombre,documento"));
        assertThat(pagina.getByText(MENSAJE_ARCHIVO_SIN_FILAS)).isVisible();
        assertThat(pagina.getByLabel("Archivo CSV")).isVisible();
        assertEquals(0, contarInscripciones());

        importar("Programación", archivoCsv("sin-columnas.csv",
                "correo,telefono", "juan@example.com,12345678"));
        assertThat(pagina.getByText(MENSAJE_ARCHIVO_SIN_COLUMNAS)).isVisible();
        assertThat(pagina.getByLabel("Archivo CSV")).isVisible();
        assertEquals(0, contarInscripciones());

        // A4: el bedel selecciona otro archivo y la importación continúa.
        importar("Programación", archivoCsv("valido.csv",
                "nombre,documento", "Juan Perez,12345678"));
        assertThat(pagina.getByText(MENSAJE_IMPORTACION)).isVisible();
        assertThat(pagina.getByText("1 personas inscriptas.")).isVisible();
        assertEquals(1, contarInscripciones());
    }

    @Test
    @UseCase(id = "UC-008", scenario = "A5: Filas rechazadas durante el procesamiento",
            businessRules = {"BR-003", "BR-004", "BR-005", "BR-008"})
    void informaElDetalleDeLasFilasRechazadasYConservaLasValidas() {
        crearTaller("Programación", 5);
        irAImportar();

        importar("Programación", archivoCsv("mixto.csv",
                "nombre,documento",
                "Valido Uno,11111111",
                ",22222222",
                "Valido Dos,33333333",
                "Valido Dos,33333333"));

        assertThat(pagina.getByText("2 personas inscriptas.")).isVisible();

        Locator filas = pagina.getByRole(AriaRole.TABLE).getByRole(AriaRole.ROW);
        assertThat(filas).hasCount(3);

        assertThat(filas.nth(0)).containsText("Fila");
        assertThat(filas.nth(0)).containsText("Motivo del rechazo");

        // BR-008: la fila rechazada informa su número (3) y el motivo.
        Locator primera = filas.nth(1).getByRole(AriaRole.CELL);
        assertThat(primera.nth(0)).hasText("3");
        assertThat(primera.nth(1)).hasText("El nombre es obligatorio.");

        // BR-005: el documento repetido en el archivo se rechaza como ya vigente.
        Locator segunda = filas.nth(2).getByRole(AriaRole.CELL);
        assertThat(segunda.nth(0)).hasText("5");
        assertThat(segunda.nth(1)).hasText("La persona ya está inscripta en el taller.");

        long tallerId = idDelTaller("Programación");
        assertEquals(2, contarVigentes(tallerId), "Se conservan las filas válidas");
        assertEquals(0, contarParticipantes("22222222"),
                "La fila rechazada no deja participante");
    }

    private void importar(String nombreTaller, Path archivo) {
        pagina.getByLabel("Taller").selectOption(new SelectOption().setLabel(nombreTaller));
        pagina.getByLabel("Archivo CSV").setInputFiles(archivo);
        confirmarLaImportacion();
    }

    private void confirmarLaImportacion() {
        pagina.getByRole(AriaRole.BUTTON,
                new Page.GetByRoleOptions().setName("Importar").setExact(true)).click();
    }

    private void irAImportar() {
        pagina.navigate(url("/inscripciones/importar"));
    }

    private Path archivoCsv(String nombre, String... lineas) {
        try {
            return Files.writeString(directorioArchivos.resolve(nombre),
                    String.join("\n", lineas), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new IllegalStateException("No se pudo preparar el archivo de prueba.", ex);
        }
    }

    private Locator menu() {
        return pagina.getByRole(AriaRole.NAVIGATION,
                new Page.GetByRoleOptions().setName("Menú principal"));
    }

    private String url(String ruta) {
        return "http://localhost:" + puerto + ruta;
    }

    private long crearTaller(String nombre, int cupo) {
        return sembrarTallerConFechaLimite(nombre, cupo, LocalDate.now(clock).plusDays(5));
    }

    private long crearTallerVencido(String nombre, int cupo) {
        return sembrarTallerConFechaLimite(nombre, cupo, LocalDate.now(clock).minusDays(1));
    }

    private long crearTallerCerrado(String nombre, int cupo) {
        jdbc.update("insert into taller (nombre, fecha, fecha_limite_inscripcion, cupo, "
                        + "inscripciones_cerradas, version) values (?, ?, ?, ?, true, 0)",
                nombre, LocalDate.now(clock).plusDays(10),
                LocalDate.now(clock).plusDays(5), cupo);
        return idDelTaller(nombre);
    }

    private long sembrarTallerConFechaLimite(String nombre, int cupo, LocalDate fechaLimite) {
        jdbc.update("insert into taller (nombre, fecha, fecha_limite_inscripcion, cupo, version) "
                        + "values (?, ?, ?, ?, 0)",
                nombre, LocalDate.now(clock).plusDays(10), fechaLimite, cupo);
        return idDelTaller(nombre);
    }

    private long idDelTaller(String nombre) {
        Long id = jdbc.queryForObject("select id from taller where nombre = ?", Long.class, nombre);
        return id == null ? 0 : id;
    }

    private int contarParticipantes() {
        Integer total = jdbc.queryForObject("select count(*) from participante", Integer.class);
        return total == null ? 0 : total;
    }

    private int contarParticipantes(String documento) {
        Integer total = jdbc.queryForObject(
                "select count(*) from participante where documento = ?", Integer.class, documento);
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
