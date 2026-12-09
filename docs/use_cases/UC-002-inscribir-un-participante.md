# Use Case: Inscribir un participante

## Overview

**Use Case ID:** UC-002  
**Use Case Name:** Inscribir un participante  
**Primary Actor:** Bedel  
**Goal:** Inscribir a un participante en un taller para que quede como inscripto vigente  
**Trigger:** Un participante pide inscribirse en un taller de extensión  
**Status:** Approved  

**Requirements:** [FR-002, NFR-001, NFR-002, C-001, C-002, C-003, C-004, C-005, C-006](../requirements.md)

## Preconditions

_Ninguna — el bedel puede solicitar una inscripción en cualquier momento._

## Main Success Scenario

1. El bedel solicita inscribir un participante.
2. El sistema muestra los talleres con inscripción abierta.
3. El bedel elige el taller e ingresa el nombre y el documento del participante.
4. El bedel confirma la inscripción.
5. El sistema valida los datos ingresados y comprueba que la inscripción del taller siga abierta —no cerrada manualmente y con la fecha actual no posterior a la fecha límite de inscripción—, que el documento no tenga otra inscripción vigente en el taller y que quede lugar en el cupo.
6. El sistema registra o actualiza al participante identificado por su documento, deja la inscripción asociada en estado vigente y muestra la confirmación.

## Alternative Flows

### A1: Datos faltantes o inválidos

**Trigger:** Faltan datos o algún dato es inválido (step 5)  
**Flow:**

1. El sistema muestra un mensaje en español que indica qué dato falta o es inválido, sin perder los datos ingresados.
2. Use case continues at step 3.

### A2: No hay talleres con inscripción abierta

**Trigger:** Ningún taller tiene la inscripción abierta (step 2)  
**Flow:**

1. El sistema muestra un mensaje en español que indica que no hay talleres con inscripción abierta.
2. Use case ends.

### A3: Cupo completo

**Trigger:** Las inscripciones vigentes ya cubren el cupo del taller (step 5)  
**Flow:**

1. El sistema muestra un mensaje en español que indica que el taller ya no tiene lugar, sin perder los datos ingresados.
2. Use case ends.

### A4: Documento ya inscripto

**Trigger:** El documento ya tiene una inscripción vigente en el taller (step 5)  
**Flow:**

1. El sistema muestra un mensaje en español que indica que el participante ya está inscripto en el taller, sin perder los datos ingresados.
2. Use case ends.

### A5: La inscripción del taller ya no está abierta

**Trigger:** La inscripción del taller dejó de estar abierta entre la elección y la confirmación, porque se cerró manualmente o venció su fecha límite de inscripción (step 5)  
**Flow:**

1. El sistema muestra un mensaje en español que indica que la inscripción del taller ya está cerrada, sin perder los datos ingresados.
2. Use case ends.

### A6: El taller cambió durante la confirmación

**Trigger:** El taller cambió entre la elección y la confirmación y la inscripción no puede decidirse sobre los datos mostrados (step 5)  
**Flow:**

1. El sistema muestra un mensaje en español que indica que el taller cambió y la inscripción no quedó hecha, sin perder los datos ingresados.
2. Use case ends.

### A7: El bedel abandona la inscripción

**Trigger:** El bedel decide no inscribir al participante (step 3)  
**Flow:**

1. El sistema descarta los datos ingresados.
2. Use case ends.

## Postconditions

### Success Postconditions

- El participante queda como inscripto vigente en el taller elegido.
- La cantidad de lugares disponibles del taller disminuye en uno.

### Failure Postconditions

- No se crea ninguna inscripción.
- Las inscripciones vigentes existentes y los datos del taller no se modifican.
- La operación no consume ningún lugar del cupo del taller.

## Business Rules

### BR-001: Datos obligatorios

El taller, el nombre y el documento son obligatorios para inscribir un participante. El taller elegido debe existir. El nombre admite hasta 100 caracteres y el documento hasta 9.

### BR-002: Cupo

No se inscribe si las inscripciones vigentes ya cubren el cupo del taller.

### BR-003: Sin duplicados

La misma persona no queda dos veces vigente en el mismo taller. La persona se reconoce por el documento. Una inscripción cancelada no impide una nueva inscripción vigente del mismo documento en el taller.

### BR-004: La inscripción nace vigente

Toda inscripción creada queda en estado vigente.

### BR-005: Inscripción abierta

Solo se ofrecen y se aceptan inscripciones en talleres con la inscripción abierta: no cerrados manualmente y con la fecha límite de inscripción no vencida. Se puede inscribir hasta la fecha límite inclusive.

### BR-006: Entidad participante

El participante se gestiona como entidad propia identificada por su documento. Si no existe un participante registrado con el documento ingresado, se crea uno nuevo con el nombre y documento indicados; si ya existe, se reutiliza esa entidad y se actualiza su nombre si difiere del registrado.
