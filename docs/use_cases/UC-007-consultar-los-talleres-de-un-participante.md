# Use Case: Consultar los talleres de un participante

## Overview

**Use Case ID:** UC-007  
**Use Case Name:** Consultar los talleres de un participante  
**Primary Actor:** Bedel  
**Goal:** Conocer el nombre del participante y el listado de sus inscripciones con taller, fecha de inicio y estado  
**Trigger:** El bedel solicita consultar los talleres de un participante  
**Status:** Approved  

**Requirements:** [FR-010, NFR-001, NFR-002, C-001, C-002, C-003, C-004](../requirements.md)

## Preconditions

_Ninguna — el bedel puede consultar en cualquier momento._

## Main Success Scenario

1. El bedel solicita consultar los talleres de un participante.
2. El sistema muestra el formulario de consulta con el documento.
3. El bedel ingresa el documento del participante y confirma la consulta.
4. El sistema valida que el documento esté presente y tenga un formato válido.
5. El sistema identifica al participante por su documento y muestra su nombre y el listado de sus inscripciones, con el taller, la fecha de inicio del taller y el estado de la inscripción; si el participante no tiene inscripciones, muestra su nombre y un aviso de que no registra inscripciones.
6. El bedel conoce los talleres en los que el participante está o estuvo inscripto y el estado de cada inscripción.

## Alternative Flows

### A1: Datos faltantes o inválidos

**Trigger:** El documento no fue ingresado o no tiene un formato válido (step 4)  
**Flow:**

1. El sistema muestra un mensaje en español que indica que el documento es obligatorio o inválido, sin perder el documento ingresado.
2. Use case continues at step 3.

### A2: Participante no registrado

**Trigger:** No existe un participante registrado con el documento ingresado (step 5)  
**Flow:**

1. El sistema muestra un mensaje en español que indica que no hay un participante registrado con ese documento.
2. Use case ends.

### A3: El bedel abandona la consulta

**Trigger:** El bedel abandona el formulario sin confirmar la consulta (step 3)  
**Flow:**

1. El sistema descarta la consulta.
2. Use case ends.

## Postconditions

### Success Postconditions

- El bedel conoce el nombre del participante y el listado de sus inscripciones con taller, fecha de inicio y estado.
- La consulta no modifica los datos de participantes, talleres ni inscripciones.

### Failure Postconditions

- No se crea, modifica ni elimina ningún dato.
- Los participantes, talleres e inscripciones conservan su estado.

## Business Rules

### BR-001: Documento obligatorio

El documento es obligatorio para consultar los talleres de un participante y admite hasta nueve caracteres.

### BR-002: Identificación por documento

El participante se identifica por su documento; la consulta devuelve el participante registrado con ese documento.

### BR-003: Datos mostrados

Se muestran el nombre del participante y, de cada inscripción, el taller, la fecha de inicio del taller y el estado de la inscripción.

### BR-004: Todas las inscripciones del participante

El listado incluye las inscripciones vigentes y las canceladas del participante, cada una con su estado. Las canceladas se muestran como constancia sin vigencia.

### BR-005: Orden del listado

Las inscripciones se ordenan por la fecha de inicio del taller, de la más reciente a la más antigua; ante fechas de inicio iguales, por el nombre del taller.

### BR-006: La consulta no modifica datos

La consulta no crea, modifica ni elimina participantes, talleres ni inscripciones.
