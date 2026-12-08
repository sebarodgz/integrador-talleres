package edu.unam.talleres.controlador;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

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
class UC001DarDeAltaUnTallerTest {

    private static final DateTimeFormatter FORMATO_FECHA =
            DateTimeFormatter.ofPattern("dd/MM/uuuu");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void limpiarBase() {
        jdbc.update("delete from inscripcion");
        jdbc.update("delete from taller");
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
                .andExpect(content().string(containsString("name=\"cupo\"")));
    }

    @Test
    @UseCase(id = "UC-001", businessRules = {"BR-001", "BR-002", "BR-003"})
    void debeDarDeAltaElTallerYMostrarLaConfirmacion() throws Exception {
        LocalDate fecha = LocalDate.now().plusDays(10);

        mockMvc.perform(post("/talleres")
                        .param("nombre", "Programación")
                        .param("fecha", fecha.format(FORMATO_FECHA))
                        .param("cupo", "20"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/talleres/nuevo"))
                .andExpect(flash().attribute("mensaje", "Taller dado de alta."));

        assertEquals(1, contarTalleres());
        assertEquals("Programación",
                jdbc.queryForObject("select nombre from taller", String.class));
        assertEquals(fecha,
                jdbc.queryForObject("select fecha from taller", LocalDate.class));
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
        LocalDate fecha = LocalDate.now().plusDays(10);

        mockMvc.perform(post("/talleres")
                        .param("nombre", "Programación")
                        .param("fecha", fecha.format(FORMATO_FECHA))
                        .param("cupo", String.valueOf(cupo)))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/talleres/nuevo"));

        assertEquals(1, contarTalleres());
        assertEquals(cupo,
                jdbc.queryForObject("select cupo from taller", Integer.class));
    }

    @Test
    @UseCase(id = "UC-001", scenario = "A1: Datos faltantes o inválidos",
            businessRules = {"BR-001"})
    void debeRechazarElAltaSinNombre() throws Exception {
        String fecha = LocalDate.now().plusDays(10).format(FORMATO_FECHA);

        debeVolverAlFormularioConError(
                "   ", fecha, "20", "El nombre es obligatorio.");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "2026-12-15"})
    @UseCase(id = "UC-001", scenario = "A1: Datos faltantes o inválidos",
            businessRules = {"BR-001"})
    void debeRechazarLaFechaVaciaOConFormatoInvalido(String fecha) throws Exception {
        debeVolverAlFormularioConError(
                "Programación", fecha, "20",
                "La fecha se carga con formato dd/mm/aaaa.");
    }

    @Test
    @UseCase(id = "UC-001", scenario = "A1: Datos faltantes o inválidos",
            businessRules = {"BR-001"})
    void debeRechazarLaFechaNoPosteriorALaActual() throws Exception {
        debeVolverAlFormularioConError(
                "Programación", LocalDate.now().format(FORMATO_FECHA), "20",
                "La fecha debe ser posterior a la fecha actual.");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "veinte"})
    @UseCase(id = "UC-001", scenario = "A1: Datos faltantes o inválidos",
            businessRules = {"BR-001", "BR-002"})
    void debeRechazarElCupoNoNumerico(String cupo) throws Exception {
        debeVolverAlFormularioConError(
                "Programación", LocalDate.now().plusDays(10).format(FORMATO_FECHA), cupo,
                "El cupo debe ser un número entero mayor que cero y menor o igual a cien.");
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 101})
    @UseCase(id = "UC-001", scenario = "A1: Datos faltantes o inválidos",
            businessRules = {"BR-002"})
    void debeRechazarElCupoFueraDeRango(int cupo) throws Exception {
        debeVolverAlFormularioConError(
                "Programación", LocalDate.now().plusDays(10).format(FORMATO_FECHA),
                String.valueOf(cupo),
                "El cupo debe ser un número entero mayor que cero y menor o igual a cien.");
    }

    @Test
    @UseCase(id = "UC-001", scenario = "A2: El bedel abandona el alta")
    void debeDescartarLosDatosCuandoElBedelAbandonaElAlta() throws Exception {
        mockMvc.perform(post("/talleres")
                        .param("nombre", "Programación")
                        .param("fecha", LocalDate.now().plusDays(10).format(FORMATO_FECHA))
                        .param("cupo", "0"))
                .andExpect(status().isOk())
                .andExpect(view().name("alta/formulario"));

        mockMvc.perform(get("/talleres/nuevo"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("formulario", FormularioAltaTaller.vacio()));

        assertEquals(0, contarTalleres());
    }

    private void debeVolverAlFormularioConError(String nombre, String fecha, String cupo,
        String error) throws Exception {

      String fechaLimite = "10/12/2026";

      mockMvc.perform(post("/talleres")
                .param("nombre", nombre)
                .param("fecha", fecha)
                .param("fechaLimiteInscripcion", fechaLimite)
                .param("cupo", cupo))
            .andExpect(status().isOk())
            .andExpect(view().name("alta/formulario"))
            .andExpect(model().attribute("formulario",
                    new FormularioAltaTaller(nombre, fecha, fechaLimite,
                            cupo, error, null)))
            .andExpect(content().string(containsString(error)));

      assertEquals(0, contarTalleres(), "No se crea ningún taller");
    }

    private int contarTalleres() {
        Integer total = jdbc.queryForObject("select count(*) from taller", Integer.class);
        return total == null ? 0 : total;
    }
}
