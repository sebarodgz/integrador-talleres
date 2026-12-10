package edu.unam.talleres.controlador;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import edu.unam.talleres.RelojTestConfig;
import org.springframework.context.annotation.Import;

import edu.unam.talleres.UseCase;
import edu.unam.talleres.dto.FormularioImportacion;
import edu.unam.talleres.dto.FilaRechazada;
import edu.unam.talleres.modelo.ConflictoDeConcurrenciaException;
import edu.unam.talleres.modelo.EstadoInscripcion;
import edu.unam.talleres.servicio.InscripcionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@Import(RelojTestConfig.class)
class UC008ImportarInscriptosDesdeCsvTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private Clock clock;

    @MockitoSpyBean
    private InscripcionService inscripciones;

    @BeforeEach
    void limpiarBase() {
        jdbc.update("delete from inscripcion");
        jdbc.update("delete from participante");
        jdbc.update("delete from taller");
    }

    @Test
    @UseCase(id = "UC-008", businessRules = {"BR-001", "BR-002", "BR-003", "BR-007", "BR-008"})
    void debeImportarElArchivoSimpleYMostrarElResultado() throws Exception {
        long tallerId = crearTaller("Programación", 5);

        MvcResult result = importar(String.valueOf(tallerId), csv(
                "nombre,documento,observaciones",
                "Juan Perez,12345678,primera fila",
                "Ana Gomez,87654321,"));

        FormularioImportacion formulario = formularioDe(result);
        assertEquals("Importación completada.", formulario.mensaje());
        assertNull(formulario.error());
        assertEquals(2, formulario.resultado().inscriptos());
        assertTrue(formulario.resultado().rechazadas().isEmpty());
        assertTrue(result.getResponse().getContentAsString()
                .contains("2 personas inscriptas."));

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
    void debeImportarElArchivoDeGoogleFormsIgnorandoLasColumnasAdicionales() throws Exception {
        long tallerId = crearTaller("Programación", 5);

        MvcResult result = importar(String.valueOf(tallerId), csv(
                "Marca temporal,Nombre y apellido,DNI,Comentarios",
                "2026-12-01 10:00:00,Juan Perez,12345678,sin comentarios"));

        assertEquals(1, formularioDe(result).resultado().inscriptos());
        assertEquals(1, contarVigentes(tallerId));
        assertEquals("Juan Perez", jdbc.queryForObject(
                "select nombre from participante where documento = ?", String.class, "12345678"));
    }

    @Test
    @UseCase(id = "UC-008", businessRules = {"BR-007"})
    void debeReutilizarElParticipanteYActualizarSuNombre() throws Exception {
        long tallerId = crearTaller("Programación", 5);
        crearParticipante("Juan Perez", "12345678");

        MvcResult result = importar(String.valueOf(tallerId), csv(
                "nombre,documento",
                "Juan Perez Gomez,12345678"));

        assertEquals(1, formularioDe(result).resultado().inscriptos());
        assertEquals(1, contarParticipantes(), "Se reutiliza el participante existente");
        assertEquals("Juan Perez Gomez", jdbc.queryForObject(
                "select nombre from participante where documento = ?", String.class, "12345678"));
        assertEquals(1, contarVigentes(tallerId));
    }

    @Test
    @UseCase(id = "UC-008", businessRules = {"BR-004", "BR-008"})
    void debeProcesarEnOrdenYConservarLasFilasValidasAntesDeUnaRechazada() throws Exception {
        long tallerId = crearTaller("Programación", 5);

        MvcResult result = importar(String.valueOf(tallerId), csv(
                "nombre,documento",
                "Valido Uno,11111111",
                "Invalido,",
                "Valido Dos,22222222"));

        FormularioImportacion formulario = formularioDe(result);
        assertEquals(2, formulario.resultado().inscriptos());
        assertEquals(List.of(new FilaRechazada(3, "El documento es obligatorio.")),
                formulario.resultado().rechazadas());
        assertEquals(2, contarVigentes(tallerId), "Se conservan las filas válidas procesadas");
        assertEquals(1, contarParticipantes("11111111"));
        assertEquals(1, contarParticipantes("22222222"));
    }

    @Test
    @UseCase(id = "UC-008", scenario = "A1: No hay talleres con inscripción abierta",
            businessRules = {"BR-001"})
    void debeAvisarCuandoNoHayTalleresConInscripcionAbierta() throws Exception {
        crearTallerVencido("Vencido", 20);
        crearTallerCerradoManualmente("Cerrado", 20);

        MvcResult result = mockMvc.perform(get("/inscripciones/importar"))
                .andExpect(status().isOk())
                .andExpect(view().name("importar/formulario"))
                .andExpect(content().string(containsString(
                        "No hay talleres con inscripción abierta para importar inscriptos.")))
                .andExpect(content().string(not(containsString("Archivo CSV"))))
                .andReturn();

        FormularioImportacion formulario = formularioDe(result);
        assertEquals("No hay talleres con inscripción abierta para importar inscriptos.",
                formulario.error());
        assertTrue(formulario.talleres().isEmpty(), "No se ofrecen talleres cerrados");
        assertEquals(0, contarInscripciones());
    }

    @Test
    @UseCase(id = "UC-008", scenario = "A2: El bedel abandona la importación")
    void debeDescartarLaImportacionCuandoElBedelAbandona() throws Exception {
        crearTaller("Programación", 5);

        MvcResult result = mockMvc.perform(get("/inscripciones/importar"))
                .andExpect(status().isOk())
                .andExpect(view().name("importar/formulario"))
                .andExpect(content().string(containsString("Importar inscriptos desde CSV")))
                .andReturn();

        FormularioImportacion formulario = formularioDe(result);
        assertNull(formulario.error());
        assertNull(formulario.resultado(), "No hay una importación en curso");
        assertEquals(1, formulario.talleres().size());
        assertEquals(0, contarInscripciones(), "No se crea ninguna inscripción");
    }

    @Test
    @UseCase(id = "UC-008", scenario = "A3: La inscripción del taller no está abierta",
            businessRules = {"BR-001", "BR-003"})
    void debeRechazarLaImportacionCuandoElTallerFueCerradoManualmente() throws Exception {
        long tallerId = crearTallerCerradoManualmente("Programación", 20);

        debeVolverConError(String.valueOf(tallerId),
                csv("nombre,documento", "Juan Perez,12345678"),
                "El taller ya no admite inscripciones.");

        assertEquals(0, contarInscripciones(), "No se registra ninguna inscripción");
    }

    @Test
    @UseCase(id = "UC-008", scenario = "A3: La inscripción del taller no está abierta",
            businessRules = {"BR-001", "BR-003"})
    void debeRechazarLaImportacionCuandoVencioLaFechaLimite() throws Exception {
        long tallerId = crearTallerVencido("Programación", 20);

        debeVolverConError(String.valueOf(tallerId),
                csv("nombre,documento", "Juan Perez,12345678"),
                "El taller ya no admite inscripciones.");

        assertEquals(0, contarInscripciones(), "No se registra ninguna inscripción");
    }

    @Test
    @UseCase(id = "UC-008", businessRules = {"BR-001"})
    void debeRechazarLaImportacionSinTaller() throws Exception {
        crearTaller("Programación", 5);

        debeVolverConError(null, csv("nombre,documento", "Juan Perez,12345678"),
                "El taller es obligatorio.");

        assertEquals(0, contarInscripciones());
    }

    @Test
    @UseCase(id = "UC-008", businessRules = {"BR-001"})
    void debeRechazarUnTallerNoNumerico() throws Exception {
        crearTaller("Programación", 5);

        debeVolverConError("no-numerico", csv("nombre,documento", "Juan Perez,12345678"),
                "El taller elegido no es válido.");

        assertEquals(0, contarInscripciones());
    }

    @Test
    @UseCase(id = "UC-008", businessRules = {"BR-001"})
    void debeRechazarUnTallerInexistente() throws Exception {
        crearTaller("Programación", 5);

        debeVolverConError("999", csv("nombre,documento", "Juan Perez,12345678"),
                "El taller elegido no es válido.");

        assertEquals(0, contarInscripciones());
    }

    @Test
    @UseCase(id = "UC-008", scenario = "A4: Archivo inválido", businessRules = {"BR-001"})
    void debeRechazarLaImportacionSinArchivo() throws Exception {
        long tallerId = crearTaller("Programación", 5);

        debeVolverConError(String.valueOf(tallerId), null, "El archivo CSV es obligatorio.");

        assertEquals(0, contarInscripciones());
    }

    @Test
    @UseCase(id = "UC-008", scenario = "A4: Archivo inválido", businessRules = {"BR-002"})
    void debeRechazarElArchivoVacio() throws Exception {
        long tallerId = crearTaller("Programación", 5);

        debeVolverConError(String.valueOf(tallerId), "   ".getBytes(StandardCharsets.UTF_8),
                "El archivo está vacío.");

        assertEquals(0, contarInscripciones());
    }

    @Test
    @UseCase(id = "UC-008", scenario = "A4: Archivo inválido", businessRules = {"BR-002"})
    void debeRechazarElArchivoSinFilasDeDatos() throws Exception {
        long tallerId = crearTaller("Programación", 5);

        debeVolverConError(String.valueOf(tallerId), csv("nombre,documento"),
                "El archivo no contiene filas de datos.");

        assertEquals(0, contarInscripciones());
    }

    @Test
    @UseCase(id = "UC-008", scenario = "A4: Archivo inválido", businessRules = {"BR-002"})
    void debeRechazarElArchivoSinColumnasRequeridas() throws Exception {
        long tallerId = crearTaller("Programación", 5);

        debeVolverConError(String.valueOf(tallerId),
                csv("correo,telefono", "juan@example.com,12345678"),
                "El archivo no contiene las columnas requeridas de nombre y documento.");

        assertEquals(0, contarInscripciones());
    }

    @Test
    @UseCase(id = "UC-008", scenario = "A4: Archivo inválido", businessRules = {"BR-002"})
    void debeRechazarElArchivoConFormatoCsvInvalido() throws Exception {
        long tallerId = crearTaller("Programación", 5);

        debeVolverConError(String.valueOf(tallerId),
                csv("nombre,documento", "\"Juan Perez,12345678"),
                "El archivo no tiene formato CSV válido.");

        assertEquals(0, contarInscripciones());
    }

    @Test
    @UseCase(id = "UC-008", scenario = "A5: Filas rechazadas durante el procesamiento",
            businessRules = {"BR-003", "BR-004", "BR-008"})
    void debeRechazarLaFilaSinNombreYConservarLasValidas() throws Exception {
        long tallerId = crearTaller("Programación", 5);

        MvcResult result = importar(String.valueOf(tallerId), csv(
                "nombre,documento",
                "Valido Uno,11111111",
                ",22222222",
                "Valido Dos,33333333"));

        FormularioImportacion formulario = formularioDe(result);
        assertEquals(2, formulario.resultado().inscriptos());
        assertEquals(List.of(new FilaRechazada(3, "El nombre es obligatorio.")),
                formulario.resultado().rechazadas());
        assertEquals(2, contarVigentes(tallerId));
        assertEquals(0, contarParticipantes("22222222"), "La fila rechazada no deja participante");
    }

    @Test
    @UseCase(id = "UC-008", scenario = "A5: Filas rechazadas durante el procesamiento",
            businessRules = {"BR-003", "BR-008"})
    void debeRechazarLaFilaSinDocumento() throws Exception {
        long tallerId = crearTaller("Programación", 5);

        MvcResult result = importar(String.valueOf(tallerId), csv(
                "nombre,documento",
                "Juan Perez,"));

        FormularioImportacion formulario = formularioDe(result);
        assertEquals(0, formulario.resultado().inscriptos());
        assertEquals(List.of(new FilaRechazada(2, "El documento es obligatorio.")),
                formulario.resultado().rechazadas());
        assertEquals(0, contarInscripciones());
    }

    @Test
    @UseCase(id = "UC-008", scenario = "A5: Filas rechazadas durante el procesamiento",
            businessRules = {"BR-005"})
    void debeRechazarElDocumentoRepetidoDentroDelMismoArchivo() throws Exception {
        long tallerId = crearTaller("Programación", 5);

        MvcResult result = importar(String.valueOf(tallerId), csv(
                "nombre,documento",
                "Juan Perez,12345678",
                "Juan Perez,12345678"));

        FormularioImportacion formulario = formularioDe(result);
        assertEquals(1, formulario.resultado().inscriptos());
        assertEquals(List.of(new FilaRechazada(3, "La persona ya está inscripta en el taller.")),
                formulario.resultado().rechazadas());
        assertEquals(1, contarVigentes(tallerId));
        assertEquals(1, contarParticipantes());
    }

    @Test
    @UseCase(id = "UC-008", scenario = "A5: Filas rechazadas durante el procesamiento",
            businessRules = {"BR-003"})
    void debeRechazarElDocumentoYaVigenteEnElTaller() throws Exception {
        long tallerId = crearTaller("Programación", 5);
        crearInscripcion(tallerId, "Juan Perez", "12345678");

        MvcResult result = importar(String.valueOf(tallerId), csv(
                "nombre,documento",
                "Juan Perez,12345678"));

        FormularioImportacion formulario = formularioDe(result);
        assertEquals(0, formulario.resultado().inscriptos());
        assertEquals(List.of(new FilaRechazada(2, "La persona ya está inscripta en el taller.")),
                formulario.resultado().rechazadas());
        assertEquals(1, contarVigentes(tallerId), "Se conserva la inscripción existente");
    }

    @Test
    @UseCase(id = "UC-008", scenario = "A5: Filas rechazadas durante el procesamiento",
            businessRules = {"BR-006"})
    void debeRechazarLasFilasSiguientesCuandoSeAgotaElCupo() throws Exception {
        long tallerId = crearTaller("Programación", 1);

        MvcResult result = importar(String.valueOf(tallerId), csv(
                "nombre,documento",
                "Juan Perez,12345678",
                "Ana Gomez,87654321"));

        FormularioImportacion formulario = formularioDe(result);
        assertEquals(1, formulario.resultado().inscriptos());
        assertEquals(List.of(new FilaRechazada(3, "El taller ya no tiene lugar.")),
                formulario.resultado().rechazadas());
        assertEquals(1, contarVigentes(tallerId), "No se supera el cupo");
    }

    @Test
    @UseCase(id = "UC-008", scenario = "A5: Filas rechazadas durante el procesamiento",
            businessRules = {"BR-009"})
    void debeRechazarLaFilaCuandoElTallerCambiaDuranteLaConfirmacion() throws Exception {
        long tallerId = crearTaller("Programación", 5);
        doThrow(new ConflictoDeConcurrenciaException(
                "El taller cambió y la inscripción no quedó hecha."))
                .when(inscripciones).inscribir(anyLong(), anyString(), eq("22222222"));

        MvcResult result = importar(String.valueOf(tallerId), csv(
                "nombre,documento",
                "Juan Perez,12345678",
                "Ana Gomez,22222222"));

        FormularioImportacion formulario = formularioDe(result);
        assertEquals(1, formulario.resultado().inscriptos());
        assertEquals(List.of(new FilaRechazada(3,
                        "El taller cambió y la inscripción no quedó hecha.")),
                formulario.resultado().rechazadas());
        assertEquals(1, contarVigentes(tallerId), "Las filas válidas se conservan");
    }

    private MvcResult importar(String tallerId, byte[] contenido) throws Exception {
        MockMultipartHttpServletRequestBuilder request = multipart("/inscripciones/importar");
        if (tallerId != null) {
            request.param("tallerId", tallerId);
        }
        if (contenido != null) {
            request.file(new MockMultipartFile("archivo", "inscriptos.csv", "text/csv", contenido));
        }
        return mockMvc.perform(request)
                .andExpect(status().isOk())
                .andExpect(view().name("importar/formulario"))
                .andReturn();
    }

    private void debeVolverConError(String tallerId, byte[] contenido, String error)
            throws Exception {
        MvcResult result = importar(tallerId, contenido);

        FormularioImportacion formulario = formularioDe(result);
        assertEquals(error, formulario.error());
        assertNull(formulario.resultado(), "No se registra una importación parcial");
        assertTrue(result.getResponse().getContentAsString().contains(error));
    }

    private FormularioImportacion formularioDe(MvcResult result) {
        return (FormularioImportacion) result.getModelAndView().getModel().get("formulario");
    }

    private static byte[] csv(String... lineas) {
        return String.join("\n", lineas).getBytes(StandardCharsets.UTF_8);
    }

    private long crearTaller(String nombre, int cupo) {
        return crearTallerConFechaLimite(nombre, cupo, LocalDate.now(clock).plusDays(5));
    }

    private long crearTallerVencido(String nombre, int cupo) {
        return crearTallerConFechaLimite(nombre, cupo, LocalDate.now(clock).minusDays(1));
    }

    private long crearTallerCerradoManualmente(String nombre, int cupo) {
        jdbc.update("insert into taller (nombre, fecha, fecha_limite_inscripcion, cupo, "
                        + "inscripciones_cerradas, version) values (?, ?, ?, ?, true, 0)",
                nombre, LocalDate.now(clock).plusDays(10),
                LocalDate.now(clock).plusDays(5), cupo);
        return idDelTaller(nombre);
    }

    private long crearTallerConFechaLimite(String nombre, int cupo, LocalDate fechaLimite) {
        jdbc.update("insert into taller (nombre, fecha, fecha_limite_inscripcion, cupo, version) "
                        + "values (?, ?, ?, ?, 0)",
                nombre, LocalDate.now(clock).plusDays(10), fechaLimite, cupo);
        return idDelTaller(nombre);
    }

    private void crearInscripcion(long tallerId, String nombre, String documento) {
        crearParticipante(nombre, documento);
        Long participanteId = jdbc.queryForObject(
                "select id from participante where documento = ?", Long.class, documento);
        jdbc.update("insert into inscripcion (taller_id, participante_id, estado) values (?, ?, ?)",
                tallerId, participanteId, EstadoInscripcion.VIGENTE.name());
    }

    private void crearParticipante(String nombre, String documento) {
        jdbc.update("insert into participante (nombre, documento) values (?, ?)", nombre, documento);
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
