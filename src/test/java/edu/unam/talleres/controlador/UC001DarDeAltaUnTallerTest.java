package edu.unam.talleres.controlador;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

import edu.unam.talleres.RelojTestConfig;
import org.springframework.context.annotation.Import;

import edu.unam.talleres.UseCase;
import edu.unam.talleres.dto.FormularioAltaTaller;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@Import(RelojTestConfig.class)
class UC001DarDeAltaUnTallerTest {

    private static final DateTimeFormatter FORMATO_FECHA =
            DateTimeFormatter.ofPattern("dd/MM/uuuu");

    private static final String MENSAJE_CUPO =
            "El cupo debe ser un número entero mayor que cero y menor o igual a cien.";
    private static final String MENSAJE_FECHA_INICIO =
            "La fecha de inicio se carga con formato dd/mm/aaaa.";
    private static final String MENSAJE_FECHA_LIMITE =
            "La fecha límite de inscripción se carga con formato dd/mm/aaaa.";
    private static final String MENSAJE_FECHA_LIMITE_INVALIDA =
            "La fecha límite de inscripción debe ser posterior a la fecha actual "
                    + "y no posterior a la fecha de inicio del taller.";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private Clock clock;

    private LocalDate hoy;

    @BeforeEach
    void limpiarBase() {
        jdbc.update("delete from inscripcion");
        jdbc.update("delete from taller");
        // ADR-009: la fecha actual sale del reloj inyectado de la aplicación.
        hoy = LocalDate.now(clock);
    }

    @Test
    @UseCase(id = "UC-001")
    void debeMostrarElFormularioDeAlta() throws Exception {
        mockMvc.perform(get("/talleres/nuevo"))
                .andExpect(status().isOk())
                .andExpect(view().name("alta/formulario"))
                .andExpect(model().attribute("formulario", FormularioAltaTaller.vacio()))
                .andExpect(content().string(containsString("Dar de alta un taller")))
                .andExpect(content().string(containsString("name=\"nombre\"")))
                .andExpect(content().string(containsString("name=\"fecha\"")))
                .andExpect(content().string(containsString("name=\"fechaLimiteInscripcion\"")))
                .andExpect(content().string(containsString("name=\"cupo\"")));
    }

    @Test
    @UseCase(id = "UC-001", businessRules = {"BR-001", "BR-002", "BR-003", "BR-004"})
    void debeDarDeAltaElTallerYMostrarLaConfirmacion() throws Exception {
        LocalDate fecha = hoy.plusDays(20);
        LocalDate fechaLimite = hoy.plusDays(10);

        mockMvc.perform(post("/talleres")
                        .param("nombre", "Programación")
                        .param("fecha", fecha.format(FORMATO_FECHA))
                        .param("fechaLimiteInscripcion", fechaLimite.format(FORMATO_FECHA))
                        .param("cupo", "20"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/talleres/nuevo"))
                .andExpect(flash().attribute("mensaje", "Taller dado de alta."));

        assertEquals(1, contarTalleres());
        assertEquals("Programación",
                jdbc.queryForObject("select nombre from taller", String.class));
        assertEquals(fecha,
                jdbc.queryForObject("select fecha from taller", LocalDate.class));
        assertEquals(fechaLimite,
                jdbc.queryForObject("select fecha_limite_inscripcion from taller",
                        LocalDate.class));
        assertEquals(20,
                jdbc.queryForObject("select cupo from taller", Integer.class));

        // UC-001 BR-003: el taller nace abierto, no existe otro estado; la fila
        // creada es un taller que puede recibir inscripciones.
        mockMvc.perform(get("/talleres/nuevo").flashAttr("mensaje", "Taller dado de alta."))
                .andExpect(status().isOk())
                .andExpect(view().name("alta/formulario"))
                .andExpect(content().string(containsString("Taller dado de alta.")));
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 100})
    @UseCase(id = "UC-001", businessRules = {"BR-002"})
    void debeAceptarElCupoMinimoYElMaximo(int cupo) throws Exception {
        mockMvc.perform(post("/talleres")
                        .param("nombre", "Programación")
                        .param("fecha", hoy.plusDays(20).format(FORMATO_FECHA))
                        .param("fechaLimiteInscripcion", hoy.plusDays(10).format(FORMATO_FECHA))
                        .param("cupo", String.valueOf(cupo)))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/talleres/nuevo"));

        assertEquals(1, contarTalleres());
        assertEquals(cupo,
                jdbc.queryForObject("select cupo from taller", Integer.class));
    }

    @Test
    @UseCase(id = "UC-001", businessRules = {"BR-004"})
    void debeAceptarLaFechaLimiteIgualALaFechaDeInicio() throws Exception {
        LocalDate fecha = hoy.plusDays(20);

        altaExitosa("Programación", fecha, fecha, 20);

        assertEquals(1, contarTalleres());
        assertEquals(fecha,
                jdbc.queryForObject("select fecha_limite_inscripcion from taller",
                        LocalDate.class));
    }

    @Test
    @UseCase(id = "UC-001", scenario = "A1: Datos faltantes o con formato inválido",
            businessRules = {"BR-001"})
    void debeRechazarElAltaSinNombre() throws Exception {
        debeVolverAlFormularioConError(
                "   ", hoy.plusDays(20).format(FORMATO_FECHA),
                hoy.plusDays(10).format(FORMATO_FECHA), "20",
                "El nombre es obligatorio.");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "2026-12-15", "31/02/2026"})
    @UseCase(id = "UC-001", scenario = "A1: Datos faltantes o con formato inválido",
            businessRules = {"BR-001"})
    void debeRechazarLaFechaDeInicioVaciaOConFormatoInvalido(String fecha) throws Exception {
        debeVolverAlFormularioConError(
                "Programación", fecha, hoy.plusDays(10).format(FORMATO_FECHA), "20",
                MENSAJE_FECHA_INICIO);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "2026-12-15", "31/02/2026"})
    @UseCase(id = "UC-001", scenario = "A1: Datos faltantes o con formato inválido",
            businessRules = {"BR-001"})
    void debeRechazarLaFechaLimiteVaciaOConFormatoInvalido(String fechaLimite) throws Exception {
        debeVolverAlFormularioConError(
                "Programación", hoy.plusDays(20).format(FORMATO_FECHA), fechaLimite, "20",
                MENSAJE_FECHA_LIMITE);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "veinte"})
    @UseCase(id = "UC-001", scenario = "A1: Datos faltantes o con formato inválido",
            businessRules = {"BR-001", "BR-002"})
    void debeRechazarElCupoVacioONoNumerico(String cupo) throws Exception {
        debeVolverAlFormularioConError(
                "Programación", hoy.plusDays(20).format(FORMATO_FECHA),
                hoy.plusDays(10).format(FORMATO_FECHA), cupo, MENSAJE_CUPO);
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 101})
    @UseCase(id = "UC-001", scenario = "A1: Datos faltantes o con formato inválido",
            businessRules = {"BR-002"})
    void debeRechazarElCupoFueraDeRango(int cupo) throws Exception {
        debeVolverAlFormularioConError(
                "Programación", hoy.plusDays(20).format(FORMATO_FECHA),
                hoy.plusDays(10).format(FORMATO_FECHA), String.valueOf(cupo), MENSAJE_CUPO);
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0})
    @UseCase(id = "UC-001", scenario = "A2: Fecha límite de inscripción inválida",
            businessRules = {"BR-004"})
    void debeRechazarLaFechaLimiteNoPosteriorALaFechaActual(int dias) throws Exception {
        LocalDate fechaLimite = hoy.plusDays(dias);

        debeVolverAlFormularioConError(
                "Programación", hoy.plusDays(20).format(FORMATO_FECHA),
                fechaLimite.format(FORMATO_FECHA), "20",
                MENSAJE_FECHA_LIMITE_INVALIDA);
    }

    @Test
    @UseCase(id = "UC-001", scenario = "A2: Fecha límite de inscripción inválida",
            businessRules = {"BR-004"})
    void debeRechazarLaFechaLimitePosteriorALaFechaDeInicio() throws Exception {
        LocalDate fecha = hoy.plusDays(20);

        debeVolverAlFormularioConError(
                "Programación", fecha.format(FORMATO_FECHA),
                fecha.plusDays(1).format(FORMATO_FECHA), "20",
                MENSAJE_FECHA_LIMITE_INVALIDA);
    }

    @Test
    @UseCase(id = "UC-001", scenario = "A3: El bedel abandona el alta")
    void debeDescartarLosDatosCuandoElBedelAbandonaElAlta() throws Exception {
        debeVolverAlFormularioConError(
                "Programación", hoy.plusDays(20).format(FORMATO_FECHA),
                hoy.plusDays(10).format(FORMATO_FECHA), "0", MENSAJE_CUPO);

        mockMvc.perform(get("/talleres/nuevo"))
                .andExpect(status().isOk())
                .andExpect(view().name("alta/formulario"))
                .andExpect(model().attribute("formulario", FormularioAltaTaller.vacio()));

        assertEquals(0, contarTalleres(), "No se crea ningún taller");
    }

    private void altaExitosa(String nombre, LocalDate fecha, LocalDate fechaLimite, int cupo)
            throws Exception {
        mockMvc.perform(post("/talleres")
                        .param("nombre", nombre)
                        .param("fecha", fecha.format(FORMATO_FECHA))
                        .param("fechaLimiteInscripcion", fechaLimite.format(FORMATO_FECHA))
                        .param("cupo", String.valueOf(cupo)))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/talleres/nuevo"))
                .andExpect(flash().attribute("mensaje", "Taller dado de alta."));
    }

    private FormularioAltaTaller debeVolverAlFormularioConError(String nombre, String fecha,
            String fechaLimite, String cupo, String error) throws Exception {

        MvcResult result = mockMvc.perform(post("/talleres")
                        .param("nombre", nombre)
                        .param("fecha", fecha)
                        .param("fechaLimiteInscripcion", fechaLimite)
                        .param("cupo", cupo))
                .andExpect(status().isOk())
                .andExpect(view().name("alta/formulario"))
                .andExpect(content().string(containsString(error)))
                .andReturn();

        FormularioAltaTaller formulario =
                (FormularioAltaTaller) result.getModelAndView().getModel().get("formulario");
        assertEquals(error, formulario.error());
        assertEquals(nombre, formulario.nombre(), "Conserva el nombre ingresado");
        assertEquals(fecha, formulario.fecha(), "Conserva la fecha de inicio ingresada");
        assertEquals(fechaLimite, formulario.fechaLimiteInscripcion(),
                "Conserva la fecha límite ingresada");
        assertEquals(cupo, formulario.cupo(), "Conserva el cupo ingresado");
        assertEquals(0, contarTalleres(), "No se crea ningún taller");
        return formulario;
    }

    private int contarTalleres() {
        Integer total = jdbc.queryForObject("select count(*) from taller", Integer.class);
        return total == null ? 0 : total;
    }
}
