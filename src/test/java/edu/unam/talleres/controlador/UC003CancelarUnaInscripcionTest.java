package edu.unam.talleres.controlador;

import java.time.LocalDate;

import edu.unam.talleres.UseCase;
import edu.unam.talleres.dto.FormularioCancelacion;
import edu.unam.talleres.modelo.EstadoInscripcion;
import edu.unam.talleres.modelo.Inscripcion;
import edu.unam.talleres.modelo.Participante;
import edu.unam.talleres.modelo.Taller;
import edu.unam.talleres.repositorio.InscripcionRepository;
import edu.unam.talleres.repositorio.ParticipanteRepository;
import edu.unam.talleres.repositorio.TallerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
class UC003CancelarUnaInscripcionTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TallerRepository talleres;

    @Autowired
    private InscripcionRepository inscripciones;

    @Autowired
    private ParticipanteRepository participantes;

    private Taller taller;

    @BeforeEach
    void limpiarYPrepararTaller() {
        inscripciones.deleteAll();
        participantes.deleteAll();
        talleres.deleteAll();
        taller = talleres.save(new Taller(
                "Programación",
                LocalDate.of(2026, 12, 20),
                LocalDate.of(2026, 12, 10),
                5,
                LocalDate.of(2026, 12, 1)));
    }

    @Test
    @UseCase(id = "UC-003", businessRules = {"BR-001", "BR-002", "BR-003"})
    void cancelaUnaInscripcionVigente() throws Exception {
        Inscripcion inscripcion = inscripciones.save(
                new Inscripcion(taller, participantes.save(
                        new Participante("Juan Perez", "12345678"))));

        mockMvc.perform(post("/inscripciones/cancelar")
                        .param("inscripcionId", inscripcion.getId().toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/inscripciones/cancelar"))
                .andExpect(flash().attribute("mensaje", "Inscripción cancelada."));

        assertEquals(0, inscripciones.countByTallerAndEstado(taller, EstadoInscripcion.VIGENTE));
        assertEquals(1, inscripciones.countByTallerAndEstado(taller, EstadoInscripcion.CANCELADA));
        assertTrue(inscripciones.findById(inscripcion.getId()).isPresent());
    }

    @Test
    @UseCase(id = "UC-003", scenario = "A1: La inscripción ya no está vigente",
            businessRules = {"BR-001"})
    void noCancelaUnaInscripcionQueYaNoEstaVigente() throws Exception {
        Inscripcion inscripcion = new Inscripcion(taller, participantes.save(
                new Participante("Juan Perez", "12345678")));
        inscripcion.cancelar();
        Inscripcion cancelada = inscripciones.save(inscripcion);

        mockMvc.perform(post("/inscripciones/cancelar")
                        .param("inscripcionId", cancelada.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(view().name("cancelar/formulario"))
                .andExpect(resultado -> {
                    FormularioCancelacion formulario = formulario(resultado);
                    assertEquals("La inscripción ya no está vigente.", formulario.error());
                });

        assertEquals(0, inscripciones.countByTallerAndEstado(taller, EstadoInscripcion.VIGENTE));
        assertEquals(1, inscripciones.countByTallerAndEstado(taller, EstadoInscripcion.CANCELADA));
    }

    @Test
    @UseCase(id = "UC-003", scenario = "A2: El bedel abandona la cancelación")
    void abandonaLaCancelacionSinCambiarElEstado() throws Exception {
        Inscripcion inscripcion = inscripciones.save(
                new Inscripcion(taller, participantes.save(
                        new Participante("Juan Perez", "12345678"))));

        mockMvc.perform(get("/inscripciones/cancelar"))
                .andExpect(status().isOk())
                .andExpect(view().name("cancelar/formulario"))
                .andExpect(resultado -> {
                    FormularioCancelacion formulario = formulario(resultado);
                    assertEquals(1, formulario.inscripciones().size());
                    assertEquals(inscripcion.getId(), formulario.inscripciones().get(0).id());
                });

        assertEquals(1, inscripciones.countByTallerAndEstado(taller, EstadoInscripcion.VIGENTE));
        assertEquals(0, inscripciones.countByTallerAndEstado(taller, EstadoInscripcion.CANCELADA));
    }

    private FormularioCancelacion formulario(MvcResult resultado) {
        return (FormularioCancelacion) resultado.getModelAndView()
                .getModel().get("formulario");
    }
}
