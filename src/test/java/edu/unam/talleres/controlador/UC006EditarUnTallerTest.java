package edu.unam.talleres.controlador;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

import edu.unam.talleres.RelojTestConfig;
import edu.unam.talleres.UseCase;
import edu.unam.talleres.dto.FormularioEdicionTaller;
import edu.unam.talleres.modelo.EstadoInscripcion;
import edu.unam.talleres.modelo.Taller;
import edu.unam.talleres.repositorio.TallerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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
class UC006EditarUnTallerTest {

    private static final DateTimeFormatter FORMATO_FECHA =
            DateTimeFormatter.ofPattern("dd/MM/uuuu");

    private static final String MENSAJE_EXITO = "Taller editado.";
    private static final String MENSAJE_CUPO =
            "El cupo debe ser un número entero mayor que cero y menor o igual a cien.";
    private static final String MENSAJE_FECHA_INICIO =
            "La fecha de inicio se carga con formato dd/mm/aaaa.";
    private static final String MENSAJE_FECHA_LIMITE =
            "La fecha límite de inscripción se carga con formato dd/mm/aaaa.";
    private static final String MENSAJE_FECHA_LIMITE_INVALIDA =
            "La fecha límite de inscripción debe ser posterior a la fecha actual "
                    + "y no posterior a la fecha de inicio del taller.";
    private static final String MENSAJE_CUPO_MENOR =
            "El nuevo cupo no puede ser inferior a la cantidad de inscriptos vigentes del taller.";
    private static final String MENSAJE_CAMBIO =
            "El taller cambió y la edición no quedó hecha. Vuelva a seleccionar el taller.";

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
    @UseCase(id = "UC-006")
    void debeListarLosTalleresConSusInscriptosVigentes() throws Exception {
        long tallerId = crearTaller("Programación", hoy.plusDays(30), hoy.plusDays(20), 5, false);
        crearInscripcion(tallerId, "Juan Perez", "12345678", EstadoInscripcion.VIGENTE);
        crearInscripcion(tallerId, "Maria Gomez", "87654321", EstadoInscripcion.CANCELADA);

        MvcResult resultado = mockMvc.perform(get("/talleres/editar")
                        .param("tallerId", String.valueOf(tallerId)))
                .andExpect(status().isOk())
                .andExpect(view().name("editar/formulario"))
                .andExpect(content().string(containsString("Editar un taller")))
                .andExpect(content().string(containsString("Programación")))
                .andExpect(content().string(containsString("name=\"tallerId\"")))
                .andExpect(content().string(containsString("name=\"version\"")))
                .andExpect(content().string(containsString("name=\"nombre\"")))
                .andExpect(content().string(containsString("name=\"fecha\"")))
                .andExpect(content().string(containsString("name=\"fechaLimiteInscripcion\"")))
                .andExpect(content().string(containsString("name=\"cupo\"")))
                .andReturn();

        FormularioEdicionTaller formulario = formulario(resultado);
        assertTrue(formulario.seleccionado());
        assertEquals(1, formulario.talleres().size());
        assertEquals(1, formulario.talleres().get(0).vigentes(),
                "Solo cuentan las inscripciones vigentes");
        assertEquals("Programación", formulario.nombre());
        assertEquals("5", formulario.cupo());
    }

    @Test
    @UseCase(id = "UC-006", businessRules = {"BR-001", "BR-002", "BR-003", "BR-005"})
    void debeEditarElTallerYConservarLasInscripciones() throws Exception {
        long tallerId = crearTaller("Programación", hoy.plusDays(30), hoy.plusDays(20), 5, false);
        crearInscripcion(tallerId, "Juan Perez", "12345678", EstadoInscripcion.VIGENTE);
        crearInscripcion(tallerId, "Maria Gomez", "87654321", EstadoInscripcion.CANCELADA);

        LocalDate nuevaFecha = hoy.plusDays(40);
        LocalDate nuevaFechaLimite = hoy.plusDays(25);

        mockMvc.perform(post("/talleres/editar")
                        .param("tallerId", String.valueOf(tallerId))
                        .param("version", String.valueOf(versionDe(tallerId)))
                        .param("nombre", "Programación Avanzada")
                        .param("fecha", nuevaFecha.format(FORMATO_FECHA))
                        .param("fechaLimiteInscripcion", nuevaFechaLimite.format(FORMATO_FECHA))
                        .param("cupo", "8"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/talleres/editar?tallerId=" + tallerId))
                .andExpect(flash().attribute("mensaje", MENSAJE_EXITO));

        assertEquals("Programación Avanzada", nombreDe(tallerId));
        assertEquals(nuevaFecha, fechaDe(tallerId));
        assertEquals(nuevaFechaLimite, fechaLimiteDe(tallerId));
        assertEquals(8, cupoDe(tallerId));
        // BR-005: las inscripciones vigentes y canceladas se conservan intactas.
        assertEquals(1, contarInscripciones(tallerId, EstadoInscripcion.VIGENTE));
        assertEquals(1, contarInscripciones(tallerId, EstadoInscripcion.CANCELADA));

        mockMvc.perform(get("/talleres/editar")
                        .param("tallerId", String.valueOf(tallerId))
                        .flashAttr("mensaje", MENSAJE_EXITO))
                .andExpect(status().isOk())
                .andExpect(view().name("editar/formulario"))
                .andExpect(content().string(containsString(MENSAJE_EXITO)));
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 100})
    @UseCase(id = "UC-006", businessRules = {"BR-002", "BR-004"})
    void debeAceptarElCupoMinimoYElMaximo(int cupo) throws Exception {
        long tallerId = crearTaller("Programación", hoy.plusDays(30), hoy.plusDays(20), 5, false);

        editarConExito(tallerId, "Programación", hoy.plusDays(30), hoy.plusDays(20), cupo);

        assertEquals(cupo, cupoDe(tallerId));
    }

    @Test
    @UseCase(id = "UC-006", businessRules = {"BR-004"})
    void debeAceptarUnCupoIgualALosInscriptosVigentes() throws Exception {
        long tallerId = crearTaller("Programación", hoy.plusDays(30), hoy.plusDays(20), 5, false);
        crearInscripcion(tallerId, "Juan Perez", "12345678", EstadoInscripcion.VIGENTE);
        crearInscripcion(tallerId, "Maria Gomez", "87654321", EstadoInscripcion.VIGENTE);

        editarConExito(tallerId, "Programación", hoy.plusDays(30), hoy.plusDays(20), 2);

        assertEquals(2, cupoDe(tallerId));
        assertEquals(2, contarInscripciones(tallerId, EstadoInscripcion.VIGENTE));
    }

    @Test
    @UseCase(id = "UC-006", businessRules = {"BR-006"})
    void debeConservarElCierreManualDeLasInscripciones() throws Exception {
        long tallerId = crearTaller("Programación", hoy.plusDays(30), hoy.plusDays(20), 5, true);
        assertTrue(estaCerrado(tallerId), "El taller parte con el cierre manual");

        editarConExito(tallerId, "Programación", hoy.plusDays(30), hoy.plusDays(20), 6);

        assertTrue(estaCerrado(tallerId), "La edición no reabre las inscripciones cerradas");
        assertEquals(6, cupoDe(tallerId));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    @UseCase(id = "UC-006", scenario = "A1: Datos faltantes o inválidos",
            businessRules = {"BR-001"})
    void debeRechazarLaEdicionSinNombre(String nombre) throws Exception {
        long tallerId = crearTaller("Programación", hoy.plusDays(30), hoy.plusDays(20), 5, false);

        debeVolverAlFormularioConError(tallerId, nombre, fmt(hoy.plusDays(30)),
                fmt(hoy.plusDays(20)), "5", "El nombre es obligatorio.");

        assertEquals("Programación", nombreDe(tallerId), "El nombre no cambia");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "2026-12-15", "31/02/2026"})
    @UseCase(id = "UC-006", scenario = "A1: Datos faltantes o inválidos",
            businessRules = {"BR-001"})
    void debeRechazarLaFechaDeInicioVaciaOConFormatoInvalido(String fecha) throws Exception {
        long tallerId = crearTaller("Programación", hoy.plusDays(30), hoy.plusDays(20), 5, false);

        debeVolverAlFormularioConError(tallerId, "Programación", fecha,
                fmt(hoy.plusDays(20)), "5", MENSAJE_FECHA_INICIO);

        assertEquals(hoy.plusDays(30), fechaDe(tallerId), "La fecha de inicio no cambia");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "2026-12-15", "31/02/2026"})
    @UseCase(id = "UC-006", scenario = "A1: Datos faltantes o inválidos",
            businessRules = {"BR-001"})
    void debeRechazarLaFechaLimiteVaciaOConFormatoInvalido(String fechaLimite) throws Exception {
        long tallerId = crearTaller("Programación", hoy.plusDays(30), hoy.plusDays(20), 5, false);

        debeVolverAlFormularioConError(tallerId, "Programación", fmt(hoy.plusDays(30)),
                fechaLimite, "5", MENSAJE_FECHA_LIMITE);

        assertEquals(hoy.plusDays(20), fechaLimiteDe(tallerId),
                "La fecha límite de inscripción no cambia");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "veinte"})
    @UseCase(id = "UC-006", scenario = "A1: Datos faltantes o inválidos",
            businessRules = {"BR-001", "BR-002"})
    void debeRechazarElCupoVacioONoNumerico(String cupo) throws Exception {
        long tallerId = crearTaller("Programación", hoy.plusDays(30), hoy.plusDays(20), 5, false);

        debeVolverAlFormularioConError(tallerId, "Programación", fmt(hoy.plusDays(30)),
                fmt(hoy.plusDays(20)), cupo, MENSAJE_CUPO);

        assertEquals(5, cupoDe(tallerId), "El cupo no cambia");
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 101})
    @UseCase(id = "UC-006", scenario = "A1: Datos faltantes o inválidos",
            businessRules = {"BR-002"})
    void debeRechazarElCupoFueraDeRango(int cupo) throws Exception {
        long tallerId = crearTaller("Programación", hoy.plusDays(30), hoy.plusDays(20), 5, false);

        debeVolverAlFormularioConError(tallerId, "Programación", fmt(hoy.plusDays(30)),
                fmt(hoy.plusDays(20)), String.valueOf(cupo), MENSAJE_CUPO);

        assertEquals(5, cupoDe(tallerId), "El cupo no cambia");
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0})
    @UseCase(id = "UC-006", scenario = "A2: Fecha límite de inscripción inválida",
            businessRules = {"BR-003"})
    void debeRechazarLaFechaLimiteNoPosteriorALaFechaActual(int dias) throws Exception {
        long tallerId = crearTaller("Programación", hoy.plusDays(30), hoy.plusDays(20), 5, false);

        debeVolverAlFormularioConError(tallerId, "Programación", fmt(hoy.plusDays(30)),
                fmt(hoy.plusDays(dias)), "5", MENSAJE_FECHA_LIMITE_INVALIDA);

        assertEquals(hoy.plusDays(20), fechaLimiteDe(tallerId),
                "La fecha límite de inscripción no cambia");
    }

    @Test
    @UseCase(id = "UC-006", scenario = "A2: Fecha límite de inscripción inválida",
            businessRules = {"BR-003"})
    void debeRechazarLaFechaLimitePosteriorALaFechaDeInicio() throws Exception {
        long tallerId = crearTaller("Programación", hoy.plusDays(30), hoy.plusDays(20), 5, false);
        LocalDate fecha = hoy.plusDays(30);

        debeVolverAlFormularioConError(tallerId, "Programación", fmt(fecha),
                fmt(fecha.plusDays(1)), "5", MENSAJE_FECHA_LIMITE_INVALIDA);

        assertEquals(hoy.plusDays(20), fechaLimiteDe(tallerId),
                "La fecha límite de inscripción no cambia");
    }

    @Test
    @UseCase(id = "UC-006", scenario = "A3: Nuevo cupo menor que los inscriptos vigentes",
            businessRules = {"BR-004"})
    void debeRechazarUnCupoMenorQueLosInscriptosVigentes() throws Exception {
        long tallerId = crearTaller("Programación", hoy.plusDays(30), hoy.plusDays(20), 5, false);
        crearInscripcion(tallerId, "Juan Perez", "12345678", EstadoInscripcion.VIGENTE);
        crearInscripcion(tallerId, "Maria Gomez", "87654321", EstadoInscripcion.VIGENTE);
        crearInscripcion(tallerId, "Pedro Diaz", "11223344", EstadoInscripcion.CANCELADA);

        debeVolverAlFormularioConError(tallerId, "Programación", fmt(hoy.plusDays(30)),
                fmt(hoy.plusDays(20)), "1", MENSAJE_CUPO_MENOR);

        assertEquals(5, cupoDe(tallerId), "El cupo no cambia");
        assertEquals(2, contarInscripciones(tallerId, EstadoInscripcion.VIGENTE));
        assertEquals(1, contarInscripciones(tallerId, EstadoInscripcion.CANCELADA));
    }

    @Test
    @UseCase(id = "UC-006", scenario = "A4: Conflicto de concurrencia")
    void debeRechazarLaEdicionCuandoElTallerCambioDesdeSuEleccion() throws Exception {
        long tallerId = crearTaller("Programación", hoy.plusDays(30), hoy.plusDays(20), 5, false);
        long versionDesactualizada = versionDe(tallerId) + 1;

        MvcResult resultado = mockMvc.perform(post("/talleres/editar")
                        .param("tallerId", String.valueOf(tallerId))
                        .param("version", String.valueOf(versionDesactualizada))
                        .param("nombre", "Programación Avanzada")
                        .param("fecha", fmt(hoy.plusDays(40)))
                        .param("fechaLimiteInscripcion", fmt(hoy.plusDays(25)))
                        .param("cupo", "8"))
                .andExpect(status().isOk())
                .andExpect(view().name("editar/formulario"))
                .andExpect(content().string(containsString(MENSAJE_CAMBIO)))
                .andReturn();

        FormularioEdicionTaller formulario = formulario(resultado);
        assertEquals(MENSAJE_CAMBIO, formulario.error());
        assertEquals(String.valueOf(versionDesactualizada), formulario.version(),
                "Conserva la versión ingresada");
        assertEquals("Programación", nombreDe(tallerId), "El taller no cambia");
        assertEquals(5, cupoDe(tallerId), "El cupo no cambia");
    }

    @Test
    @UseCase(id = "UC-006", scenario = "A4: Conflicto de concurrencia")
    void debeAvisarCuandoSeProduceUnConflictoDeConcurrencia() throws Exception {
        long tallerId = crearTaller("Programación", hoy.plusDays(30), hoy.plusDays(20), 5, false);

        doThrow(new ObjectOptimisticLockingFailureException(Taller.class, tallerId))
                .when(talleres).findById(anyLong());

        debeVolverAlFormularioConError(tallerId, "Programación", fmt(hoy.plusDays(30)),
                fmt(hoy.plusDays(20)), "5", MENSAJE_CAMBIO);

        assertEquals("Programación", nombreDe(tallerId), "La edición no quedó hecha");
        assertEquals(5, cupoDe(tallerId), "El cupo no cambia");
    }

    @Test
    @UseCase(id = "UC-006", scenario = "A5: El bedel abandona la edición")
    void debeDescartarLaEdicionCuandoElBedelAbandona() throws Exception {
        long tallerId = crearTaller("Programación", hoy.plusDays(30), hoy.plusDays(20), 5, false);

        MvcResult resultado = mockMvc.perform(get("/talleres/editar")
                        .param("tallerId", String.valueOf(tallerId)))
                .andExpect(status().isOk())
                .andExpect(view().name("editar/formulario"))
                .andReturn();

        FormularioEdicionTaller formulario = formulario(resultado);
        assertEquals("Programación", formulario.nombre(), "Muestra los datos vigentes");

        mockMvc.perform(get("/talleres/editar"))
                .andExpect(status().isOk())
                .andExpect(view().name("editar/formulario"));

        assertEquals("Programación", nombreDe(tallerId), "El taller no cambia");
        assertEquals(5, cupoDe(tallerId), "El cupo no cambia");
    }

    private void editarConExito(long tallerId, String nombre, LocalDate fecha, LocalDate fechaLimite,
            int cupo) throws Exception {
        mockMvc.perform(post("/talleres/editar")
                        .param("tallerId", String.valueOf(tallerId))
                        .param("version", String.valueOf(versionDe(tallerId)))
                        .param("nombre", nombre)
                        .param("fecha", fmt(fecha))
                        .param("fechaLimiteInscripcion", fmt(fechaLimite))
                        .param("cupo", String.valueOf(cupo)))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/talleres/editar?tallerId=" + tallerId))
                .andExpect(flash().attribute("mensaje", MENSAJE_EXITO));
    }

    private FormularioEdicionTaller debeVolverAlFormularioConError(long tallerId, String nombre,
            String fecha, String fechaLimite, String cupo, String error) throws Exception {
        long version = versionDe(tallerId);

        MvcResult resultado = mockMvc.perform(post("/talleres/editar")
                        .param("tallerId", String.valueOf(tallerId))
                        .param("version", String.valueOf(version))
                        .param("nombre", nombre)
                        .param("fecha", fecha)
                        .param("fechaLimiteInscripcion", fechaLimite)
                        .param("cupo", cupo))
                .andExpect(status().isOk())
                .andExpect(view().name("editar/formulario"))
                .andExpect(content().string(containsString(error)))
                .andReturn();

        FormularioEdicionTaller formulario = formulario(resultado);
        assertEquals(error, formulario.error());
        assertEquals(String.valueOf(tallerId), formulario.tallerId(),
                "Conserva el taller elegido");
        assertEquals(String.valueOf(version), formulario.version(), "Conserva la versión");
        assertEquals(nombre, formulario.nombre(), "Conserva el nombre ingresado");
        assertEquals(fecha, formulario.fecha(), "Conserva la fecha de inicio ingresada");
        assertEquals(fechaLimite, formulario.fechaLimiteInscripcion(),
                "Conserva la fecha límite ingresada");
        assertEquals(cupo, formulario.cupo(), "Conserva el cupo ingresado");
        return formulario;
    }

    private FormularioEdicionTaller formulario(MvcResult resultado) {
        return (FormularioEdicionTaller) resultado.getModelAndView()
                .getModel().get("formulario");
    }

    private long crearTaller(String nombre, LocalDate fecha, LocalDate fechaLimite, int cupo,
            boolean cerradas) {
        jdbc.update("insert into taller (nombre, fecha, fecha_limite_inscripcion, cupo, "
                        + "inscripciones_cerradas, version) values (?, ?, ?, ?, ?, 0)",
                nombre, fecha, fechaLimite, cupo, cerradas);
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

    private String fmt(LocalDate fecha) {
        return fecha.format(FORMATO_FECHA);
    }

    private long versionDe(long tallerId) {
        return jdbc.queryForObject("select version from taller where id = ?", Long.class, tallerId);
    }

    private String nombreDe(long tallerId) {
        return jdbc.queryForObject("select nombre from taller where id = ?", String.class, tallerId);
    }

    private LocalDate fechaDe(long tallerId) {
        return jdbc.queryForObject("select fecha from taller where id = ?", LocalDate.class, tallerId);
    }

    private LocalDate fechaLimiteDe(long tallerId) {
        return jdbc.queryForObject("select fecha_limite_inscripcion from taller where id = ?",
                LocalDate.class, tallerId);
    }

    private int cupoDe(long tallerId) {
        return jdbc.queryForObject("select cupo from taller where id = ?", Integer.class, tallerId);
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
