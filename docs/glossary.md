# Glossary — Talleres

| Term | Definition | Avoid |
|------|------------|-------|
| Bedel | Persona de bedelía que opera la aplicación. Es el único actor. | Usuario, Administrador |
| Taller | Actividad de extensión con nombre, fecha de inicio, fecha límite de inscripción y cupo que nace con la inscripción abierta y recibe inscripciones. | Curso |
| Participante | Persona que se inscribe a un taller, identificada por nombre y documento. | Alumno, Cliente |
| Inscripción | Vínculo entre un participante y un taller. Es vigente hasta que se cancela; cancelada queda como constancia sin vigencia. | Anotación, Registro, Reserva |
| Inscripción vigente | Inscripción en estado VIGENTE que ocupa un lugar del cupo del taller mientras no se cancele. | Inscripción activa |
| Inscripción cancelada | Inscripción en estado CANCELADA que se conserva como constancia, no ocupa un lugar del cupo y no puede volver a cancelarse. | Inscripción eliminada |
| Inscripto | Participante que tiene una inscripción vigente en un taller; es lo que lista la consulta de inscriptos. | Alumno, Asistente |
| Fecha de inicio | Fecha en que comienza el taller. La fecha límite de inscripción no puede ser posterior a ella. | Fecha del taller |
| Fecha límite de inscripción | Última fecha en que un taller admite inscripciones; se admite hasta esa fecha inclusive. | Fecha de cierre, Fecha tope |
| Inscripción abierta | Condición del taller que admite nuevas inscripciones: no fue cerrado manualmente y no venció su fecha límite de inscripción. | Inscripción habilitada |
| Cierre de inscripciones | Acción del bedel que impide nuevas inscripciones en un taller antes de su fecha límite, sin cancelar ni modificar las inscripciones existentes. | Clausura |
| Cupo | Cantidad máxima de inscripciones vigentes que admite un taller. Entero mayor que cero y menor o igual que cien. | Capacidad, Vacante |
| Documento | Dato que identifica a un participante y distingue si la misma persona ya está vigente en el taller. | DNI, Cédula |
| Importación de inscriptos | Acción del bedel que inscribe en lote a los participantes de un archivo CSV en un taller, aplicando a cada fila las mismas reglas que la inscripción individual. | Carga masiva |
