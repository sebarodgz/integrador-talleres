package edu.unam.talleres.servicio;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

import edu.unam.talleres.dto.ConsultaFormulario;
import edu.unam.talleres.dto.InscriptoOpcion;
import edu.unam.talleres.dto.TallerOpcion;
import edu.unam.talleres.modelo.ConsultaException;
import edu.unam.talleres.modelo.EstadoInscripcion;
import edu.unam.talleres.modelo.Inscripcion;
import edu.unam.talleres.repositorio.InscripcionRepository;
import edu.unam.talleres.repositorio.TallerRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ConsultaService {

    private static final int INSCRIPTOS_POR_PAGINA = 10;

    private final TallerRepository talleres;

    private final InscripcionRepository inscripciones;

    public ConsultaService(TallerRepository talleres, InscripcionRepository inscripciones) {
        this.talleres = talleres;
        this.inscripciones = inscripciones;
    }

    @Transactional(readOnly = true)
    public List<TallerOpcion> talleres() {
        return talleres.findAllByOrderByIdAsc().stream()
                .map(taller -> new TallerOpcion(taller.getId(), taller.getNombre()))
                .toList();
    }

    @Transactional(readOnly = true)
    public ConsultaFormulario formulario(String tallerId, String desde, String hasta, String mensaje) {
        return new ConsultaFormulario(talleres(), texto(tallerId), texto(desde), texto(hasta), false,
                mensaje, List.of(), 0, 0, 0);
    }

    @Transactional(readOnly = true)
    public ConsultaFormulario consultar(String tallerId, String desde, String hasta, int pagina) {
        Filtro filtro = filtro(tallerId, desde, hasta);
        Specification<Inscripcion> specification = specification(filtro);
        int indice = Math.max(pagina, 0);
        Page<Inscripcion> resultado = inscripciones.findAll(specification,
                PageRequest.of(indice, INSCRIPTOS_POR_PAGINA, Sort.by("id")));
        if (resultado.isEmpty() && resultado.getTotalPages() > 0) {
            resultado = inscripciones.findAll(specification, PageRequest.of(
                    resultado.getTotalPages() - 1, INSCRIPTOS_POR_PAGINA, Sort.by("id")));
        }
        return new ConsultaFormulario(talleres(), texto(tallerId), texto(desde), texto(hasta), true, null,
                resultado.getContent().stream().map(this::aOpcion).toList(), resultado.getNumber(),
                resultado.getTotalPages(), resultado.getTotalElements());
    }

    // UC-004 BR-006: la descarga incluye todos los inscriptos vigentes que cumplen los
    // filtros aplicados, no solo los de la página visible, sin modificar los datos.
    @Transactional(readOnly = true)
    public String exportarCsv(String tallerId, String desde, String hasta) {
        Filtro filtro = filtro(tallerId, desde, hasta);
        StringBuilder csv = new StringBuilder("Taller,Nombre,Documento\n");
        for (Inscripcion inscripcion : inscripciones.findAll(specification(filtro), Sort.by("id"))) {
            InscriptoOpcion inscripto = aOpcion(inscripcion);
            csv.append(campoCsv(inscripto.taller())).append(',')
                    .append(campoCsv(inscripto.nombre())).append(',')
                    .append(campoCsv(inscripto.documento())).append('\n');
        }
        return csv.toString();
    }

    private Specification<Inscripcion> specification(Filtro filtro) {
        return (root, query, criterios) -> {
            List<Predicate> condiciones = new ArrayList<>();
            // UC-004 BR-001: la consulta muestra únicamente las inscripciones en estado vigente.
            condiciones.add(criterios.equal(root.get("estado"), EstadoInscripcion.VIGENTE));
            // UC-004 BR-003: si se elige un taller, la consulta se limita a ese taller.
            if (filtro.tallerId() != null) {
                condiciones.add(criterios.equal(root.get("taller").get("id"), filtro.tallerId()));
            }
            // UC-004 BR-004: el rango se aplica sobre la fecha de inicio del taller, con
            // extremos inclusivos y sin límite cuando el extremo no se ingresa.
            if (filtro.desde() != null) {
                condiciones.add(criterios.greaterThanOrEqualTo(root.get("taller").get("fecha"),
                        filtro.desde()));
            }
            if (filtro.hasta() != null) {
                condiciones.add(criterios.lessThanOrEqualTo(root.get("taller").get("fecha"),
                        filtro.hasta()));
            }
            return criterios.and(condiciones.toArray(Predicate[]::new));
        };
    }

    // UC-004 BR-002: de cada inscripto se muestran el taller, el nombre y el documento.
    private InscriptoOpcion aOpcion(Inscripcion inscripcion) {
        return new InscriptoOpcion(inscripcion.getTaller().getNombre(),
                inscripcion.getParticipante().getNombre(),
                inscripcion.getParticipante().getDocumento());
    }

    private Filtro filtro(String tallerId, String desde, String hasta) {
        Long id = parsearTaller(tallerId);
        LocalDate inicio = parsearFecha(desde);
        LocalDate fin = parsearFecha(hasta);
        // UC-004 BR-004: el desde no puede ser posterior al hasta.
        if (inicio != null && fin != null && inicio.isAfter(fin)) {
            throw new ConsultaException("El rango de fechas es inválido.");
        }
        return new Filtro(id, inicio, fin);
    }

    private static Long parsearTaller(String tallerId) {
        if (tallerId == null || tallerId.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(tallerId.strip());
        }
        catch (NumberFormatException excepcion) {
            throw new ConsultaException("El taller seleccionado no es válido.");
        }
    }

    // UC-004 A1: una fecha con formato inválido se informa como rango de fechas inválido.
    private static LocalDate parsearFecha(String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(valor.strip());
        }
        catch (DateTimeParseException excepcion) {
            throw new ConsultaException("El rango de fechas es inválido.");
        }
    }

    private static String texto(String valor) {
        return valor == null ? "" : valor.strip();
    }

    private static String campoCsv(String valor) {
        String texto = valor == null ? "" : valor;
        return '"' + texto.replace("\"", "\"\"") + '"';
    }

    private record Filtro(Long tallerId, LocalDate desde, LocalDate hasta) {
    }
}
