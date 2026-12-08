# Entity Model

## Entity Relationship Diagram

```mermaid
erDiagram
    TALLER ||--o{ INSCRIPCION : "recibe"
```

### TALLER

Actividad de extensión con nombre, fecha de inicio, fecha límite de inscripción y cupo que recibe inscripciones y puede cerrarlas manualmente.

| Attribute | Description | Data Type | Length/Precision | Validation Rules |
|-----------|-------------|-----------|------------------|------------------|
| id | Identificador único del taller | Long | 19 | Primary Key, Sequence |
| nombre | Nombre del taller | String | 100 | Not Null |
| fecha | Fecha de inicio del taller | Date | - | Not Null |
| fecha_limite_inscripcion | Última fecha en que el taller admite inscripciones | Date | - | Not Null |
| cupo | Cantidad máxima de inscripciones vigentes | Integer | 10 | Not Null, Min: 1, Max: 100 |
| inscripciones_cerradas | Indica si el bedel cerró manualmente las inscripciones | Boolean | 1 | Not Null |
| version | Versión para bloqueo optimista | Long | 19 | Not Null |

**Constraints:** La fecha límite de inscripción es estrictamente posterior a la fecha de alta (fecha actual) y no posterior a la fecha de inicio del taller. La inscripción está abierta cuando no fue cerrada manualmente y la fecha actual no es posterior a la fecha límite de inscripción. El cierre manual solo se admite mientras la inscripción siga abierta y la fecha actual sea estrictamente anterior a la fecha límite de inscripción; no cancela ni modifica las inscripciones existentes.

### INSCRIPCION

Vínculo entre un participante y un taller, vigente hasta su cancelación.

| Attribute | Description | Data Type | Length/Precision | Validation Rules |
|-----------|-------------|-----------|------------------|------------------|
| id | Identificador único de la inscripción | Long | 19 | Primary Key, Sequence |
| taller_id | Taller al que pertenece la inscripción | Long | 19 | Not Null, Foreign Key (TALLER.id) |
| nombre | Nombre del participante | String | 100 | Not Null |
| documento | Documento que identifica al participante | String | 9 | Not Null |
| estado | Vigencia de la inscripción | String | 20 | Not Null, Values: VIGENTE, CANCELADA |

**Constraints:** La cantidad de inscripciones en estado VIGENTE de un taller no supera su cupo. El par taller y documento es único entre inscripciones en estado VIGENTE. Solo una inscripción en estado VIGENTE puede pasar a CANCELADA.
