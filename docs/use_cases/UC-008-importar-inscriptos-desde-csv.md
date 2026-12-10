# Use Case: Importar inscriptos desde CSV

## Overview

**Use Case ID:** UC-008  
**Use Case Name:** Importar inscriptos desde CSV  
**Primary Actor:** Bedel  
**Goal:** Inscribir en lote a los participantes de un archivo CSV en un taller, aplicando a cada fila las mismas reglas que la inscripción individual, y conocer el detalle de las filas rechazadas  
**Trigger:** El bedel solicita importar inscriptos desde un archivo CSV en un taller  
**Status:** Approved

**Requirements:** [FR-011, NFR-001, NFR-002, C-001, C-002, C-003, C-004, C-005, C-006](../requirements.md)

## Preconditions

- Existe al menos un taller dado de alta por UC-001.

## Main Success Scenario

1. El bedel solicita importar inscriptos desde un archivo CSV.
2. El sistema muestra los talleres con inscripción abierta y el campo para seleccionar el archivo CSV.
3. El bedel elige el taller y selecciona el archivo CSV con la lista de participantes.
4. El bedel confirma la importación.
5. El sistema comprueba que la inscripción del taller siga abierta.
6. El sistema valida que el archivo tenga formato CSV válido, al menos una fila de datos y encabezados reconocidos de nombre y documento (tanto en formato simple como en exportaciones de Google Forms con Marca temporal/Timestamp y variantes como Nombre y apellido o DNI, ignorando columnas adicionales).
7. El sistema procesa el archivo fila por fila en el orden en que aparecen y aplica a cada fila las reglas de la inscripción individual: datos obligatorios, cupo disponible, sin otra inscripción vigente del mismo documento en el taller y taller con inscripción abierta; reutiliza o crea el participante y deja la inscripción vigente.
8. El sistema informa cuántas personas se inscribieron y el detalle de cada fila rechazada, indicando el número de fila y el motivo del rechazo.
9. El bedel conoce el resultado de la importación: los participantes que quedaron inscriptos vigentes y las filas que no pudieron inscribirse con su motivo.

## Alternative Flows

### A1: No hay talleres con inscripción abierta

**Trigger:** Ningún taller tiene la inscripción abierta (step 2)  
**Flow:**

1. El sistema muestra un mensaje en español que indica que no hay talleres con inscripción abierta para importar inscriptos.
2. Use case ends.

### A2: El bedel abandona la importación

**Trigger:** El bedel decide no importar los inscriptos (step 3)  
**Flow:**

1. El sistema descarta la importación.
2. Use case ends.

### A3: La inscripción del taller no está abierta

**Trigger:** El taller se cerró manualmente o venció su fecha límite de inscripción entre la elección y la confirmación (step 5)  
**Flow:**

1. El sistema muestra un mensaje en español que indica que el taller ya no admite inscripciones.
2. El sistema no registra ninguna inscripción.
3. Use case ends.

### A4: Archivo inválido

**Trigger:** El archivo está vacío, contiene solo encabezados sin filas de datos, no tiene formato CSV válido o no contiene las columnas requeridas de nombre y documento (step 6)
**Flow:**

1. El sistema muestra un mensaje en español que indica el motivo por el que se rechaza el archivo, sin registrar ninguna inscripción.
2. El bedel puede seleccionar otro archivo.
3. Use case continues at step 3.

### A5: Filas rechazadas durante el procesamiento

**Trigger:** Una fila no cumple las reglas de la inscripción individual: faltan el nombre o el documento, el documento ya está vigente en el taller o se repite dentro del archivo, no queda cupo, el taller dejó de admitir inscripciones o se produce un conflicto de concurrencia porque el taller cambió durante la confirmación de la fila (step 7)
**Flow:**

1. El sistema rechaza esa fila, informa su número de fila y el motivo del rechazo, y conserva inscriptas las filas válidas procesadas antes.
2. El sistema continúa con la fila siguiente del archivo.
3. Use case continues at step 8.

## Postconditions

### Success Postconditions

- Cada fila válida del archivo queda como inscripción vigente del taller elegido.
- El participante de cada fila válida queda registrado o actualizado por su documento.
- La cantidad de lugares disponibles del taller disminuye en una cantidad igual a las inscripciones creadas.
- El bedel conoce la cantidad de personas inscriptas y el detalle de las filas rechazadas con su motivo.
- Las filas rechazadas no dejan inscripciones ni consumen lugares del cupo.

### Failure Postconditions

- Cuando la importación no se completa, no queda ninguna inscripción parcial ni un lugar del cupo consumido por una fila que no llegó a inscribirse.
- Los datos del taller, de los participantes y de las inscripciones existentes se conservan.
- Las inscripciones vigentes del taller no superan su cupo y el mismo participante no queda dos veces vigente en el taller.

## Business Rules

### BR-001: Datos obligatorios

El taller y el archivo CSV son obligatorios para importar inscriptos. El taller elegido debe existir y tener la inscripción abierta.

### BR-002: Formato del archivo

El archivo debe tener formato CSV válido, contener al menos una fila de datos y presentar columnas reconocidas de nombre y documento (formato simple o exportación de Google Forms con Marca temporal/Timestamp y variantes de encabezado como Nombre y apellido o DNI, ignorando columnas adicionales). Si está vacío, no tiene filas de datos, no tiene formato CSV válido o no contiene las columnas requeridas, se rechaza el archivo completo sin registrar inscripciones.

### BR-003: Mismas reglas que la inscripción individual

Cada fila se valida con las mismas reglas que la inscripción individual: nombre y documento obligatorios, cupo disponible, sin otra inscripción vigente del mismo documento en el taller y taller con inscripción abierta, es decir, no cerrado manualmente y con la fecha límite de inscripción no vencida.

### BR-004: Procesamiento en orden y rechazo por fila

Las filas se procesan en el orden en que aparecen en el archivo. El rechazo de una fila no anula las filas válidas del mismo archivo: cada fila que cumple las reglas queda inscripta.

### BR-005: Duplicado dentro del mismo archivo

Si un documento se repite dentro del mismo archivo, la primera fila válida se inscribe y las filas siguientes con ese documento se rechazan por estar ya vigente en el taller.

### BR-006: Cupo agotado durante el procesamiento

Si el cupo se agota durante el procesamiento, las filas siguientes se rechazan aunque cumplan las demás reglas, y las filas válidas ya procesadas se conservan inscriptas.

### BR-007: Entidad participante

El participante se gestiona como entidad propia identificada por su documento. Si no existe un participante registrado con el documento de la fila, se crea uno nuevo con el nombre y documento indicados; si ya existe, se reutiliza esa entidad y se actualiza su nombre si difiere del registrado.

### BR-008: Informe del resultado

Al finalizar, el sistema informa cuántas personas se inscribieron y el detalle de cada fila rechazada, indicando el número de fila y el motivo del rechazo.

### BR-009: Cupo y unicidad bajo concurrencia

El cupo y la unicidad de la inscripción vigente se validan con control de concurrencia optimista, de modo que la importación nunca deja superado el cupo ni al mismo participante dos veces vigente en el taller.
