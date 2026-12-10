package edu.unam.talleres.servicio;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import edu.unam.talleres.dto.DatosParticipanteCsv;
import edu.unam.talleres.dto.FilaRechazada;
import edu.unam.talleres.dto.ResultadoImportacion;
import edu.unam.talleres.dto.TallerOpcion;
import edu.unam.talleres.modelo.ConflictoDeConcurrenciaException;
import edu.unam.talleres.modelo.ImportacionException;
import edu.unam.talleres.modelo.InscripcionException;
import edu.unam.talleres.modelo.Taller;
import edu.unam.talleres.repositorio.TallerRepository;
import org.springframework.stereotype.Service;

@Service
public class ImportacionInscriptosService {

    private final TallerRepository talleres;

    private final InscripcionService inscripciones;

    private final List<EstrategiaParseoCsv> estrategias;

    private final Clock clock;

    public ImportacionInscriptosService(TallerRepository talleres, InscripcionService inscripciones,
            List<EstrategiaParseoCsv> estrategias, Clock clock) {
        this.talleres = talleres;
        this.inscripciones = inscripciones;
        this.estrategias = estrategias;
        this.clock = clock;
    }

    public List<TallerOpcion> talleres() {
        return inscripciones.talleres();
    }

    // UC-008 BR-001: el taller y el archivo CSV son obligatorios y el taller debe existir.
    // UC-008 A3: si el taller dejó de admitir inscripciones, no se registra ninguna inscripción.
    // UC-008 BR-004: las filas se procesan en orden y el rechazo de una no anula las anteriores.
    // UC-008 BR-005 / BR-006 / BR-009: cada fila se delega a la inscripción individual, que
    // revalida duplicados, cupo y concurrencia optimista.
    public ResultadoImportacion importar(Long tallerId, byte[] contenido) {
        if (tallerId == null) {
            throw new ImportacionException("El taller es obligatorio.");
        }
        if (contenido == null) {
            throw new ImportacionException("El archivo CSV es obligatorio.");
        }
        // ADR-009: la fecha actual sale del reloj inyectado de la aplicación.
        LocalDate hoy = LocalDate.now(clock);
        Taller taller = talleres.findById(tallerId)
                .orElseThrow(() -> new ImportacionException("El taller elegido no es válido."));
        if (!taller.inscripcionAbierta(hoy)) {
            throw new ImportacionException("El taller ya no admite inscripciones.");
        }
        List<List<String>> filas = leerCsv(contenido);
        if (filas.isEmpty()) {
            throw new ImportacionException("El archivo está vacío.");
        }
        List<String> encabezados = filas.get(0);
        boolean hayDatos = filas.stream().skip(1).anyMatch(fila -> !esVacia(fila));
        if (!hayDatos) {
            throw new ImportacionException("El archivo no contiene filas de datos.");
        }
        EstrategiaParseoCsv estrategia = estrategias.stream()
                .filter(candidata -> candidata.soporta(encabezados))
                .findFirst()
                .orElseThrow(() -> new ImportacionException(
                        "El archivo no contiene las columnas requeridas de nombre y documento."));
        int inscriptos = 0;
        List<FilaRechazada> rechazadas = new ArrayList<>();
        for (int i = 1; i < filas.size(); i++) {
            List<String> fila = filas.get(i);
            if (esVacia(fila)) {
                continue;
            }
            DatosParticipanteCsv datos = estrategia.extraer(encabezados, fila);
            try {
                // UC-008 BR-003 / BR-007: mismas reglas que la inscripción individual y
                // participante reutilizado o creado por su documento.
                inscripciones.inscribir(tallerId, datos.nombre(), datos.documento());
                inscriptos++;
            } catch (InscripcionException | ConflictoDeConcurrenciaException ex) {
                // UC-008 A5 / BR-008: informa la fila y el motivo, y conserva las anteriores.
                rechazadas.add(new FilaRechazada(i + 1, ex.getMessage()));
            }
        }
        // UC-008 BR-008: informe del resultado de la importación.
        return new ResultadoImportacion(inscriptos, rechazadas);
    }

    private static boolean esVacia(List<String> fila) {
        return fila.stream().allMatch(campo -> campo == null || campo.isBlank());
    }

    // UC-008 BR-002: valida el formato CSV y rechaza el archivo completo si está mal formado.
    private static List<List<String>> leerCsv(byte[] contenido) {
        String texto = new String(contenido, StandardCharsets.UTF_8);
        if (texto.isBlank()) {
            return List.of();
        }
        List<List<String>> filas = new ArrayList<>();
        List<String> fila = new ArrayList<>();
        StringBuilder campo = new StringBuilder();
        boolean enComillas = false;
        for (int i = 0; i < texto.length(); i++) {
            char caracter = texto.charAt(i);
            if (enComillas) {
                if (caracter == '"') {
                    if (i + 1 < texto.length() && texto.charAt(i + 1) == '"') {
                        campo.append('"');
                        i++;
                    } else {
                        enComillas = false;
                    }
                } else {
                    campo.append(caracter);
                }
            } else if (caracter == '"') {
                if (campo.toString().isBlank()) {
                    campo.setLength(0);
                    enComillas = true;
                } else {
                    campo.append(caracter);
                }
            } else if (caracter == ',') {
                fila.add(campo.toString());
                campo.setLength(0);
            } else if (caracter == '\n') {
                fila.add(campo.toString());
                campo.setLength(0);
                filas.add(fila);
                fila = new ArrayList<>();
            } else if (caracter != '\r') {
                campo.append(caracter);
            }
        }
        if (enComillas) {
            throw new ImportacionException("El archivo no tiene formato CSV válido.");
        }
        if (campo.length() > 0 || !fila.isEmpty()) {
            fila.add(campo.toString());
            filas.add(fila);
        }
        return filas;
    }
}
