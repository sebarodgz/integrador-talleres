package edu.unam.talleres.controlador;

import java.nio.charset.StandardCharsets;

import edu.unam.talleres.modelo.ConsultaException;
import edu.unam.talleres.servicio.ConsultaService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/talleres")
public class ConsultaController {

    private final ConsultaService consultas;

    public ConsultaController(ConsultaService consultas) {
        this.consultas = consultas;
    }

    @GetMapping("")
    public String consultar(@RequestParam(required = false) String tallerId,
            @RequestParam(required = false) String desde,
            @RequestParam(required = false) String hasta,
            @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "false") boolean consultado,
            Model model) {
        model.addAttribute("formulario", consultado
                ? consultas.consultar(tallerId, desde, hasta, pagina)
                : consultas.formulario(tallerId, desde, hasta, null));
        return "consultar/inscriptos";
    }

    @GetMapping("/csv")
    public ResponseEntity<byte[]> csv(@RequestParam(required = false) String tallerId,
            @RequestParam(required = false) String desde,
            @RequestParam(required = false) String hasta) {
        byte[] contenido = consultas.exportarCsv(tallerId, desde, hasta).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"inscriptos.csv\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(contenido);
    }

    @ExceptionHandler(ConsultaException.class)
    public String rangoInvalido(ConsultaException excepcion, HttpServletRequest peticion, Model model) {
        model.addAttribute("formulario", consultas.formulario(
                peticion.getParameter("tallerId"),
                peticion.getParameter("desde"),
                peticion.getParameter("hasta"),
                excepcion.getMessage()));
        return "consultar/inscriptos";
    }
}
