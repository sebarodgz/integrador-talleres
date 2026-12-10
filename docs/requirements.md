# Requirements — Talleres

Source: `docs/vision.md`. Single actor (bedel), no login.
Project convention: user stories in Spanish as
`Como [rol], quiero [objetivo] para que [beneficio].`

## Functional Requirements

| ID | Title | User Story | Priority | Status |
|----|-------|------------|----------|--------|
| FR-001 | Dar de alta un taller | Como bedel, quiero dar de alta un taller con nombre, fecha de inicio, fecha límite de inscripción y cupo para que los participantes puedan inscribirse hasta esa fecha. | High | Open |
| FR-002 | Inscribir un participante | Como bedel, quiero inscribir a un participante con nombre y documento en un taller con inscripción abierta y con lugar para que quede como inscripto vigente. | High | Open |
| FR-003 | Cancelar una inscripción | Como bedel, quiero cancelar una inscripción vigente para que el lugar vuelva al cupo y se conserve constancia de que existió. | High | Open |
| FR-004 | Consultar inscriptos | Como bedel, quiero consultar los inscriptos vigentes de un taller para que sepa quién sigue inscripto. | High | Open |
| FR-005 | Cerrar las inscripciones de un taller | Como bedel, quiero cerrar manualmente las inscripciones de un taller antes de su fecha límite para que no se admitan nuevas inscripciones aunque el plazo siga vigente. | High | Open |
| FR-006 | Editar un taller | Como bedel, quiero editar el nombre, la fecha de inicio, la fecha límite de inscripción y el cupo de un taller existente para que sus datos queden corregidos sin cancelar ni modificar las inscripciones. | High | Open |
| FR-007 | Filtrar inscriptos por rango de fechas | Como bedel, quiero filtrar los inscriptos vigentes por rango de fecha de inicio del taller, con un desde y un hasta, para que encuentre a los participantes de los talleres que le interesan. | High | Open |
| FR-008 | Descargar el listado en CSV | Como bedel, quiero descargar en formato CSV el listado de inscriptos vigentes resultante de los filtros aplicados para que pueda usarlo fuera de la aplicación sin modificar las tablas de la base de datos. | Medium | Open |
| FR-009 | Paginar los resultados de la consulta | Como bedel, quiero ver paginados los resultados de la consulta para que pueda recorrer listados extensos sin cargar todo de una vez. | Medium | Open |
| FR-010 | Consultar los talleres de un participante | Como bedel, quiero consultar los talleres de un participante ingresando su documento para que vea su nombre y el listado de sus inscripciones con taller, fecha de inicio y estado de la inscripción. | High | Open |
| FR-011 | Importar inscriptos desde CSV | Como bedel, quiero importar inscriptos en lote subiendo un archivo CSV a un taller para que se inscriba cada fila válida con las mismas reglas que la inscripción individual y obtenga el detalle de las filas rechazadas. | High | Open |

## Non-Functional Requirements

| ID | Title | Requirement | Category | Priority | Status |
|----|-------|-------------|----------|----------|--------|
| NFR-001 | Tiempo de respuesta | Cada página de la aplicación debe responder en menos de 2 segundos en la máquina de bedelía. | Performance | High | Open |
| NFR-002 | Mensajes comprensibles | El 100% de los rechazos de una regla de negocio debe mostrar un mensaje en español en la misma pantalla y conservar el 100% de los datos ingresados. | Usability | High | Open |

## Constraints

| ID | Title | Constraint | Category | Source | Priority | Status |
|----|-------|------------|----------|--------|----------|--------|
| C-001 | Plataforma de ejecución | El backend debe ejecutarse en Java 21 con Spring Boot en un único módulo Maven. | Technical | | High | Open |
| C-002 | Persistencia | La persistencia debe usar Spring Data JPA con H2 y migraciones Flyway, con `ddl-auto=validate` y `open-in-view=false`. | Technical | | High | Open |
| C-003 | Presentación | La interfaz debe implementarse con Spring MVC y plantillas JTE con Bootstrap 5.3.3 dentro del marco `layout/marco.jte`. | Technical | | High | Open |
| C-004 | Sin seguridad | La aplicación no debe tener usuarios, contraseñas, roles, sesión ni Spring Security. | Technical | | High | Open |
| C-005 | Concurrencia | El cupo y la unicidad de la inscripción vigente deben validarse con control de concurrencia optimista; no se admite bloqueo pesimista ni aislamiento serializable. | Technical | ADR-003 | High | Open |
| C-006 | Zona horaria | La fecha actual de la aplicación debe obtenerse de un reloj fijado a `America/Argentina/Buenos_Aires`, nunca del reloj del entorno. | Technical | ADR-009 | High | Open |
