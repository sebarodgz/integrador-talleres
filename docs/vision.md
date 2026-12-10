# El problema

En la facultad, la inscripción a los talleres de extensión se anota en papel o en planillas sueltas. Se supera el cupo, la misma persona queda anotada dos veces y nadie sabe con certeza quién sigue inscripto. El resultado es tiempo perdido en la bedelía y talleres que arrancan con la lista mal armada.

# La visión

Se propone una aplicación web simple que registre cada taller, cada participante y cada inscripción, y que impida superar el cupo o anotar dos veces a la misma persona. Dar de alta un taller, editarlo, inscribir de forma individual o mediante la importación de un archivo CSV, cancelar, cerrar inscripciones y consultar tanto los inscriptos de un taller como los talleres de un participante debe poder hacerse desde la bedelía, sin planillas.

# Quiénes participan

La aplicación la usa la bedelía, abierta en esa máquina. Hay un solo actor, el bedel. No hay usuarios, contraseñas, roles ni inicio de sesión.

- **Bedel**: da de alta un taller, edita los datos de un taller existente, inscribe a un participante de forma individual o importando un archivo CSV, cancela una inscripción vigente, consulta los inscriptos de un taller, consulta los talleres de un participante y puede cerrar las inscripciones de un taller.

# Los talleres

Cada taller tiene nombre, fecha de inicio, fecha límite de inscripción y cupo. El cupo es un entero mayor que cero. Al darlo de alta, la inscripción queda abierta y se pueden recibir inscripciones hasta la fecha límite inclusive, salvo que el bedel la cierre manualmente antes.

# La edición de talleres

El bedel puede corregir el nombre, la fecha de inicio, la fecha límite de inscripción y el cupo de un taller existente.

Reglas:

- Los datos modificados deben respetar las mismas reglas de validación que se aplican al dar de alta un taller.
- El cupo debe ser un entero mayor que cero y menor o igual a cien.
- El nuevo cupo no puede ser inferior a la cantidad de inscripciones vigentes del taller.
- La edición no cancela ni modifica las inscripciones existentes.
- La edición de un taller no reabre las inscripciones que fueron cerradas manualmente.
- Si los datos ingresados incumplen alguna regla, no se guarda ninguna modificación.

# Los participantes

Cada participante es una entidad propia identificada unívocamente por su documento, con nombre y documento obligatorios. Un mismo participante puede inscribirse en distintos talleres y conserva su historial de inscripciones.

# La inscripción

El bedel inscribe a un participante, con nombre y documento, en un taller cuya inscripción esté abierta y que todavía tenga lugar.

Reglas:

- No se inscribe si las inscripciones vigentes ya cubren el cupo.
- La misma persona no queda dos veces vigente en el mismo taller. La persona se reconoce por el documento.
- Si el documento ya corresponde a un participante registrado, se reutiliza esa entidad participante (actualizando su nombre si difiere); si no existe, se crea el participante.
- Solo se admiten inscripciones hasta la fecha límite inclusive y mientras la inscripción no haya sido cerrada manualmente.

# La importación de inscriptos

El bedel puede seleccionar un taller y subir un archivo CSV con una lista de participantes (por ejemplo, un listado simple con nombre y documento o las respuestas exportadas de un formulario de Google Forms) para inscribirlos en lote.

Reglas:

- El sistema procesa el archivo fila por fila en el orden en que aparecen y aplica a cada fila las mismas reglas que la inscripción individual: datos obligatorios (nombre y documento), cupo disponible, sin duplicados vigentes en el mismo taller, reutilización o creación de la entidad participante, fecha límite vigente y taller no cerrado manualmente.
- El rechazo de una fila no anula las filas válidas del mismo archivo: cada fila que cumple las reglas queda inscripta.
- Si dentro del mismo archivo aparece un documento repetido o se agota el cupo durante el procesamiento, la primera fila válida se inscribe y las siguientes se rechazan con su motivo correspondiente.
- Al finalizar, el sistema informa cuántas personas se inscribieron y el detalle de cada fila rechazada, indicando el número de fila y el motivo del rechazo.
- Si el archivo está vacío, no tiene formato CSV válido o no contiene las columnas requeridas de nombre y documento, se rechaza el archivo completo con un mensaje comprensible sin registrar inscripciones.

# El cierre de inscripciones

El bedel puede cerrar manualmente las inscripciones de un taller antes de su fecha límite. Una vez cerradas, el taller no admite nuevas inscripciones, aunque todavía no haya llegado la fecha límite.

El cierre no cancela ni modifica las inscripciones existentes.

# La cancelación

El bedel cancela una inscripción vigente. El lugar vuelve al cupo. La inscripción no se borra: queda registro de que existió y deja de estar vigente. Solo se puede cancelar una inscripción vigente.

# La consulta

El bedel consulta los inscriptos vigentes de un taller, o de todos los talleres filtrando por rango de fecha de inicio del taller (desde y hasta), con resultados paginados. Además, puede descargar en formato CSV el listado de inscriptos vigentes resultante de los filtros aplicados, sin modificar las tablas de la base de datos.

También puede consultar los talleres asociados a un participante ingresando su documento, visualizando el nombre del participante y el listado de sus inscripciones (taller, fecha de inicio y estado de la inscripción).