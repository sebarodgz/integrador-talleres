# Use Case: Cerrar las inscripciones de un taller

## Overview

**Use Case ID:** UC-005  
**Use Case Name:** Cerrar las inscripciones de un taller  
**Primary Actor:** Bedel  
**Goal:** Cerrar manualmente las inscripciones de un taller para que no se admitan nuevas inscripciones aunque siga vigente su fecha límite  
**Trigger:** El bedel solicita cerrar las inscripciones de un taller de extensión  
**Status:** Approved

**Requirements:** [FR-005, NFR-001, NFR-002, C-001, C-002, C-003, C-004](../requirements.md)

## Preconditions

- Existe al menos un taller dado de alta por UC-001.

## Main Success Scenario

1. El bedel solicita cerrar las inscripciones de un taller.
2. El sistema muestra los talleres cuyas inscripciones siguen abiertas y cuya fecha límite de inscripción es posterior a la fecha actual.
3. El bedel elige el taller y confirma el cierre de inscripciones.
4. El sistema comprueba que la inscripción del taller siga abierta y que la fecha actual sea estrictamente anterior a la fecha límite de inscripción.
5. El sistema cierra las inscripciones del taller y muestra la confirmación.

## Alternative Flows

### A1: No hay talleres que puedan cerrarse

**Trigger:** Ningún taller tiene la inscripción abierta y una fecha límite de inscripción posterior a la fecha actual (step 2)
**Flow:**

1. El sistema muestra un mensaje en español que indica que no hay talleres cuyas inscripciones puedan cerrarse manualmente.
2. Use case ends.

### A2: El taller ya no puede cerrarse manualmente

**Trigger:** El taller ya fue cerrado o su fecha límite de inscripción dejó de ser posterior a la fecha actual entre la elección y la confirmación (step 4)
**Flow:**

1. El sistema muestra un mensaje en español que indica que el taller ya fue cerrado o alcanzó su fecha límite de inscripción y no puede cerrarse manualmente.
2. Use case ends.

### A3: El taller cambió durante la confirmación

**Trigger:** El taller cambió entre la elección y la confirmación y el cierre no puede decidirse sobre los datos mostrados (step 4)  
**Flow:**

1. El sistema muestra un mensaje en español que indica que el taller cambió y el cierre no quedó hecho.
2. Use case ends.

### A4: El bedel abandona el cierre

**Trigger:** El bedel decide no cerrar las inscripciones del taller (step 3)  
**Flow:**

1. El sistema descarta el cierre solicitado.
2. Use case ends.

## Postconditions

### Success Postconditions

- El taller queda con las inscripciones cerradas y no admite nuevas inscripciones aunque no haya vencido su fecha límite de inscripción.
- Las inscripciones existentes se conservan sin cancelarse ni modificarse.
- El taller sigue disponible para consultar sus inscriptos vigentes.

### Failure Postconditions

- Ningún taller cambia su estado de inscripción.
- Las inscripciones existentes no se cancelan ni se modifican.
- La fecha límite de inscripción de los talleres no se modifica.

## Business Rules

### BR-001: Cierre anticipado

El bedel puede cerrar manualmente las inscripciones de un taller antes de su fecha límite de inscripción.

### BR-002: Efecto del cierre

Una vez cerradas las inscripciones, el taller no admite nuevas inscripciones aunque no haya llegado su fecha límite de inscripción.

### BR-003: El cierre no altera las inscripciones

El cierre no cancela ni modifica las inscripciones existentes, sean vigentes o canceladas.

### BR-004: Solo talleres con inscripción abierta

Solo puede cerrarse un taller cuya inscripción esté abierta. Un taller ya cerrado o con su fecha límite de inscripción vencida no admite un nuevo cierre.
