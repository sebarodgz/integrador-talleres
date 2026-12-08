package edu.unam.talleres.controlador;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.List;

import edu.unam.talleres.dto.FormularioEdicionTaller;
import edu.unam.talleres.dto.TallerEditable;
import edu.unam.talleres.modelo.ConflictoDeConcurrenciaException;
import edu.unam.talleres.modelo.TallerException;
import edu.unam.talleres.servicio.TallerService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/talleres/editar")
public class EditarTallerController {

    private static final DateTimeFormatter FORMATO_FECHA =
            DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT);

    private final TallerService talleres;

    public EditarTallerController(TallerService talleres) {
        this.talleres = talleres;
    }

    @GetMapping
    public String formulario(@RequestParam(required = false) Long tallerId, Model model) {
        Object mensaje = model.getAttribute("mensaje");
        String textoMensaje = mensaje == null ? null : mensaje.toString();
        List<TallerEditable> lista = talleres.talleres();
        if (tallerId == null) {
            model.addAttribute("formulario", new FormularioEdicionTaller(lista, "", "", "", "", "", "",
                    null, textoMensaje));
            return "editar/formulario";
        }
        return lista.stream().filter(taller -> taller.id().equals(tallerId)).findFirst()
                .map(taller -> {
                    model.addAttribute("formulario", new FormularioEdicionTaller(lista,
                            taller.id().toString(), Long.toString(taller.version()), taller.nombre(),
                            taller.fechaTexto(), taller.fechaLimiteTexto(),
                            Integer.toString(taller.cupo()), null, textoMensaje));
                    return "editar/formulario";
                })
                .orElse("redirect:/talleres/editar");
    }

    @PostMapping
    public String confirmar(@RequestParam(required = false) String tallerId,
            @RequestParam(required = false) String version,
            @RequestParam(required = false) String nombre,
            @RequestParam(required = false) String fecha,
            @RequestParam(required = false) String fechaLimiteInscripcion,
            @RequestParam(required = false) String cupo,
            Model model, RedirectAttributes redirect) {
        try {
            Long id = taller(tallerId);
            talleres.editar(id, version(version), texto(nombre), fecha(fecha),
                    fechaLimite(fechaLimiteInscripcion), cupo(cupo));
            redirect.addFlashAttribute("mensaje", "Taller editado.");
            return "redirect:/talleres/editar?tallerId=" + id;
        } catch (TallerException | ConflictoDeConcurrenciaException ex) {
            model.addAttribute("formulario", new FormularioEdicionTaller(talleres.talleres(),
                    texto(tallerId), texto(version), texto(nombre), texto(fecha),
                    texto(fechaLimiteInscripcion), texto(cupo), ex.getMessage(), null));
            return "editar/formulario";
        }
    }

    private String texto(String valor) {
        return valor == null ? "" : valor;
    }

    private Long taller(String texto) {
        try {
            return Long.valueOf(texto.strip());
        } catch (NumberFormatException | NullPointerException ex) {
            throw new TallerException("El taller es obligatorio.");
        }
    }

    private long version(String texto) {
        try {
            return Long.parseLong(texto.strip());
        } catch (NumberFormatException | NullPointerException ex) {
            throw new ConflictoDeConcurrenciaException(
                    "El taller cambió y la edición no quedó hecha. Vuelva a seleccionar el taller.");
        }
    }

    private LocalDate fecha(String texto) {
        return fecha(texto, "La fecha de inicio se carga con formato dd/mm/aaaa.");
    }

    private LocalDate fechaLimite(String texto) {
        return fecha(texto, "La fecha límite de inscripción se carga con formato dd/mm/aaaa.");
    }

    private LocalDate fecha(String texto, String mensaje) {
        try {
            return LocalDate.parse(texto.strip(), FORMATO_FECHA);
        } catch (DateTimeParseException | NullPointerException ex) {
            throw new TallerException(mensaje);
        }
    }

    private int cupo(String texto) {
        try {
            return Integer.parseInt(texto.strip());
        } catch (NumberFormatException | NullPointerException ex) {
            throw new TallerException(
                    "El cupo debe ser un número entero mayor que cero y menor o igual a cien.");
        }
    }
}
