# Use Case: Editar un taller

## Overview

**Use Case ID:** UC-006  
**Use Case Name:** Editar un taller  
**Primary Actor:** Bedel  
**Goal:** Corregir el nombre, la fecha de inicio, la fecha límite de inscripción y el cupo de un taller existente sin cancelar ni modificar las inscripciones  
**Trigger:** El bedel solicita corregir los datos de un taller existente  
**Status:** Approved

**Requirements:** [FR-006, NFR-001, NFR-002, C-001, C-002, C-003, C-004](../requirements.md)

## Preconditions

- Existe al menos un taller dado de alta por UC-001.

## Main Success Scenario

1. El bedel solicita editar un taller.
2. El sistema muestra los talleres existentes con su nombre, fecha de inicio, fecha límite de inscripción, cupo y cantidad de inscriptos vigentes.
3. El bedel elige el taller y modifica el nombre, la fecha de inicio, la fecha límite de inscripción o el cupo.
4. El bedel confirma la edición.
5. El sistema valida que los datos ingresados respeten las reglas del alta: datos obligatorios, formatos válidos, cupo entre uno y cien, fecha límite de inscripción posterior a la fecha actual y no posterior a la fecha de inicio. Además, comprueba que el nuevo cupo no sea inferior a la cantidad de inscripciones vigentes del taller.
6. El sistema guarda los datos del taller y muestra la confirmación.

## Alternative Flows

### A1: Datos faltantes o inválidos

**Trigger:** Faltan datos, algún dato tiene formato inválido o el cupo no es un entero entre uno y cien (step 5) 
**Flow:**

1. El sistema muestra un mensaje en español que indica qué dato falta o es inválido, sin perder los datos ingresados.
2. Use case continues at step 3.

### A2: Fecha límite de inscripción inválida

**Trigger:** La fecha límite de inscripción no es posterior a la fecha actual o es posterior a la fecha de inicio del taller (step 5)  
**Flow:**

1. El sistema muestra un mensaje en español que indica que la fecha límite de inscripción debe ser posterior a la fecha actual y no posterior a la fecha de inicio del taller, sin perder los datos ingresados.
2. Use case continues at step 3.

### A3: Nuevo cupo menor que los inscriptos vigentes

**Trigger:** El nuevo cupo es inferior a la cantidad de inscripciones vigentes del taller (step 5)  
**Flow:**

1. El sistema muestra un mensaje en español que indica que el nuevo cupo no puede ser inferior a la cantidad de inscriptos vigentes del taller, sin perder los datos ingresados.
2. Use case continues at step 3.

### A4: Conflicto de concurrencia

**Trigger:** El taller cambió desde su elección o se produce un conflicto de concurrencia durante la confirmación de la edición (steps 5-6)
**Flow:**

1. El sistema rechaza la edición y muestra un mensaje en español en la misma pantalla, conservando los datos ingresados.
2. El bedel debe volver a seleccionar el taller para realizar una nueva edición sobre sus datos actualizados.
3. Use case continues at step 2.

### A5: El bedel abandona la edición

**Trigger:** El bedel decide no editar el taller (step 3)  
**Flow:**

1. El sistema descarta los datos ingresados.
2. Use case ends.

## Postconditions

### Success Postconditions

- El taller queda con el nombre, la fecha de inicio, la fecha límite de inscripción y el cupo corregidos.
- Las inscripciones existentes, vigentes y canceladas, se conservan sin cancelarse ni modificarse.
- El taller conserva su condición de cierre manual: la edición no reabre las inscripciones que fueron cerradas manualmente.
- La cantidad de inscripciones vigentes del taller no supera su cupo.

### Failure Postconditions

- Ningún taller modifica sus datos.
- Las inscripciones existentes no se cancelan ni se modifican.
- El nombre, la fecha de inicio, la fecha límite de inscripción y el cupo de los talleres existentes se conservan.

## Business Rules

### BR-001: Datos obligatorios

El nombre, la fecha de inicio, la fecha límite de inscripción y el cupo son obligatorios para editar un taller. Las fechas se cargan con formato dd/mm/aaaa.

### BR-002: Cupo mayor que cero

El cupo es un entero mayor que cero y menor o igual a cien.

### BR-003: Fecha límite de inscripción

La fecha límite de inscripción debe ser estrictamente posterior a la fecha actual y no posterior a la fecha de inicio del taller.

### BR-004: Nuevo cupo no inferior a los inscriptos vigentes

El nuevo cupo no puede ser inferior a la cantidad de inscripciones vigentes del taller.

### BR-005: La edición no altera las inscripciones

La edición no cancela ni modifica las inscripciones existentes, sean vigentes o canceladas.

### BR-006: La edición no reabre las inscripciones cerradas

Editar un taller no reabre las inscripciones que fueron cerradas manualmente.
