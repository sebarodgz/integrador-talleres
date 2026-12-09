package edu.unam.talleres.servicio;

import java.util.List;

import edu.unam.talleres.dto.FormularioConsultaParticipante;
import edu.unam.talleres.dto.InscripcionDelParticipante;
import edu.unam.talleres.modelo.ConsultaException;
import edu.unam.talleres.modelo.EstadoInscripcion;
import edu.unam.talleres.modelo.Inscripcion;
import edu.unam.talleres.modelo.Participante;
import edu.unam.talleres.repositorio.InscripcionRepository;
import edu.unam.talleres.repositorio.ParticipanteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ConsultaParticipanteService {

    private final ParticipanteRepository participantes;

    private final InscripcionRepository inscripciones;

    public ConsultaParticipanteService(ParticipanteRepository participantes,
            InscripcionRepository inscripciones) {
        this.participantes = participantes;
        this.inscripciones = inscripciones;
    }

    // UC-007 BR-006: la consulta solo lee y no modifica participantes, talleres ni inscripciones.
    @Transactional(readOnly = true)
    public FormularioConsultaParticipante consultar(String documento) {
        // UC-007 BR-001: el documento es obligatorio y admite hasta nueve caracteres.
        if (documento == null || documento.isBlank()) {
            throw new ConsultaException("El documento es obligatorio.");
        }
        String documentoLimpio = documento.strip();
        if (documentoLimpio.length() > 9) {
            throw new ConsultaException("El documento no puede superar los 9 caracteres.");
        }
        // UC-007 BR-002: el participante se identifica por su documento.
        // UC-007 A2: si no existe un participante con ese documento, se informa el rechazo.
        Participante participante = participantes.findByDocumento(documentoLimpio)
                .orElseThrow(() -> new ConsultaException(
                        "No hay un participante registrado con ese documento."));
        // UC-007 BR-004: el listado incluye las inscripciones vigentes y las canceladas.
        // UC-007 BR-005: el orden lo resuelve la consulta del repositorio.
        List<InscripcionDelParticipante> filas = inscripciones
                .findByParticipanteOrderByTallerFechaDescTallerNombreAsc(participante).stream()
                .map(this::aFila)
                .toList();
        return new FormularioConsultaParticipante(documentoLimpio, true, null,
                participante.getNombre(), filas);
    }

    // UC-007 BR-003: de cada inscripción se muestran el taller, la fecha de inicio del taller
    // y el estado de la inscripción.
    private InscripcionDelParticipante aFila(Inscripcion inscripcion) {
        return new InscripcionDelParticipante(inscripcion.getTaller().getNombre(),
                inscripcion.getTaller().getFecha(), estado(inscripcion.getEstado()));
    }

    // UC-007 BR-004: las canceladas se muestran como constancia sin vigencia.
    private static String estado(EstadoInscripcion estado) {
        return estado == EstadoInscripcion.VIGENTE ? "Vigente" : "Cancelada";
    }
}
