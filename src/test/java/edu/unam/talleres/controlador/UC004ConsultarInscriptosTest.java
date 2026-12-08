package edu.unam.talleres.controlador;

import java.time.LocalDate;

import edu.unam.talleres.UseCase;
import edu.unam.talleres.dto.ConsultaFormulario;
import edu.unam.talleres.modelo.EstadoInscripcion;
import edu.unam.talleres.modelo.Inscripcion;
import edu.unam.talleres.modelo.Taller;
import edu.unam.talleres.repositorio.InscripcionRepository;
import edu.unam.talleres.repositorio.TallerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
class UC004ConsultarInscriptosTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TallerRepository talleres;

    @Autowired
    private InscripcionRepository inscripciones;

    private Taller taller;

    @BeforeEach
    void limpiarYPrepararTaller() {
        inscripciones.deleteAll();
        talleres.deleteAll();
        taller = talleres.save(new Taller(
                "Programación",
                LocalDate.of(2026, 12, 20),
                LocalDate.of(2026, 12, 10),
                5,
                LocalDate.of(2026, 12, 1)));
    }

    @Test
    @UseCase(id = "UC-004", businessRules = {"BR-001", "BR-002"})
    void muestraLosInscriptosVigentesDelTaller() throws Exception {
        inscripciones.save(new Inscripcion(taller, "Juan Perez", "12345678"));
        inscripciones.save(new Inscripcion(taller, "Maria Gomez", "87654321"));
        Inscripcion cancelada = new Inscripcion(taller, "Pedro Diaz", "11223344");
        cancelada.cancelar();
        inscripciones.save(cancelada);

        mockMvc.perform(get("/talleres").param("tallerId", taller.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(view().name("consultar/inscriptos"))
                .andExpect(resultado -> {
                    ConsultaFormulario formulario = formulario(resultado);
                    assertTrue(formulario.consultado());
                    assertEquals("Programación", formulario.tallerNombre());
                    assertEquals(2, formulario.inscriptos().size());
                    assertEquals("Juan Perez", formulario.inscriptos().get(0).nombre());
                    assertEquals("12345678", formulario.inscriptos().get(0).documento());
                    assertEquals("Maria Gomez", formulario.inscriptos().get(1).nombre());
                    assertEquals("87654321", formulario.inscriptos().get(1).documento());
                });
    }

    @Test
    @UseCase(id = "UC-004", scenario = "A1: Taller sin inscriptos vigentes",
            businessRules = {"BR-001"})
    void muestraMensajeCuandoElTallerNoTieneInscriptosVigentes() throws Exception {
        Inscripcion cancelada = new Inscripcion(taller, "Pedro Diaz", "11223344");
        cancelada.cancelar();
        inscripciones.save(cancelada);

        mockMvc.perform(get("/talleres").param("tallerId", taller.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(view().name("consultar/inscriptos"))
                .andExpect(resultado -> {
                    ConsultaFormulario formulario = formulario(resultado);
                    assertTrue(formulario.consultado());
                    assertTrue(formulario.inscriptos().isEmpty());
                });

        assertEquals(0, inscripciones.countByTallerAndEstado(taller, EstadoInscripcion.VIGENTE));
        assertEquals(1, inscripciones.countByTallerAndEstado(taller, EstadoInscripcion.CANCELADA));
    }

    @Test
    @UseCase(id = "UC-004", scenario = "A2: El bedel abandona la consulta")
    void abandonaLaConsultaSinElegirTaller() throws Exception {
        inscripciones.save(new Inscripcion(taller, "Juan Perez", "12345678"));

        mockMvc.perform(get("/talleres"))
                .andExpect(status().isOk())
                .andExpect(view().name("consultar/inscriptos"))
                .andExpect(resultado -> {
                    ConsultaFormulario formulario = formulario(resultado);
                    assertFalse(formulario.consultado());
                    assertTrue(formulario.inscriptos().isEmpty());
                    assertEquals(1, formulario.talleres().size());
                    assertEquals(taller.getId(), formulario.talleres().get(0).id());
                });

        assertEquals(1, inscripciones.countByTallerAndEstado(taller, EstadoInscripcion.VIGENTE));
    }

    private ConsultaFormulario formulario(MvcResult resultado) {
        return (ConsultaFormulario) resultado.getModelAndView()
                .getModel().get("formulario");
    }
}
