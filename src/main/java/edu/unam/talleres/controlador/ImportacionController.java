package edu.unam.talleres.controlador;

import java.io.IOException;

import edu.unam.talleres.dto.FormularioImportacion;
import edu.unam.talleres.dto.ResultadoImportacion;
import edu.unam.talleres.modelo.ImportacionException;
import edu.unam.talleres.servicio.ImportacionInscriptosService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

@Controller
@RequestMapping("/inscripciones")
public class ImportacionController {

    private final ImportacionInscriptosService importaciones;

    public ImportacionController(ImportacionInscriptosService importaciones) {
        this.importaciones = importaciones;
    }

    @GetMapping("/importar")
    public String formulario(Model model) {
        var talleres = importaciones.talleres();
        // UC-008 A1: avisa cuando ningún taller tiene la inscripción abierta.
        String error = talleres.isEmpty()
                ? "No hay talleres con inscripción abierta para importar inscriptos."
                : null;
        model.addAttribute("formulario", new FormularioImportacion(talleres, "", error, null, null));
        return "importar/formulario";
    }

    @PostMapping("/importar")
    public String importar(@RequestParam(required = false) String tallerId,
            @RequestParam(name = "archivo", required = false) MultipartFile archivo, Model model) {
        try {
            Long id = taller(tallerId);
            byte[] contenido = archivo == null || archivo.isEmpty() ? null : archivo.getBytes();
            ResultadoImportacion resultado = importaciones.importar(id, contenido);
            model.addAttribute("formulario", new FormularioImportacion(importaciones.talleres(),
                    tallerId == null ? "" : tallerId, null, "Importación completada.", resultado));
            return "importar/formulario";
        } catch (ImportacionException ex) {
            return formularioConError(tallerId, ex.getMessage(), model);
        } catch (IOException ex) {
            return formularioConError(tallerId, "No se pudo leer el archivo CSV.", model);
        }
    }

    private String formularioConError(String tallerId, String error, Model model) {
        model.addAttribute("formulario", new FormularioImportacion(importaciones.talleres(),
                tallerId == null ? "" : tallerId, error, null, null));
        return "importar/formulario";
    }

    private static Long taller(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(texto.strip());
        } catch (NumberFormatException ex) {
            throw new ImportacionException("El taller elegido no es válido.");
        }
    }
}
