package edu.unam.talleres.controlador;

import java.util.List;

import edu.unam.talleres.dto.FormularioConsultaParticipante;
import edu.unam.talleres.modelo.ConsultaException;
import edu.unam.talleres.servicio.ConsultaParticipanteService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/participantes")
public class ConsultaParticipanteController {

    private final ConsultaParticipanteService consultas;

    public ConsultaParticipanteController(ConsultaParticipanteService consultas) {
        this.consultas = consultas;
    }

    @GetMapping("")
    public String consultar(@RequestParam(required = false) String documento,
            @RequestParam(defaultValue = "false") boolean consultado, Model model) {
        model.addAttribute("formulario", consultado
                ? consultas.consultar(documento)
                : new FormularioConsultaParticipante(texto(documento), false, null, null,
                        List.of()));
        return "participante/talleres";
    }

    // UC-007 A1 / A2: el rechazo vuelve al formulario conservando el documento ingresado.
    @ExceptionHandler(ConsultaException.class)
    public String rechazo(ConsultaException excepcion, HttpServletRequest peticion, Model model) {
        model.addAttribute("formulario", new FormularioConsultaParticipante(
                texto(peticion.getParameter("documento")), false, excepcion.getMessage(), null,
                List.of()));
        return "participante/talleres";
    }

    private static String texto(String valor) {
        return valor == null ? "" : valor.strip();
    }
}
