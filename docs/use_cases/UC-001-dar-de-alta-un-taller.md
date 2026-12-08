# Use Case: Dar de alta un taller

## Overview

**Use Case ID:** UC-001  
**Use Case Name:** Dar de alta un taller  
**Primary Actor:** Bedel  
**Goal:** Dar de alta un taller abierto para que pueda recibir inscripciones hasta su fecha límite de inscripción  
**Trigger:** El bedel solicita registrar un nuevo taller de extensión  
**Status:** Approved  

**Requirements:** [FR-001, NFR-001, NFR-002, C-001, C-002, C-003, C-004](../requirements.md)

## Preconditions

_Ninguna — el bedel puede dar de alta un taller en cualquier momento._

## Main Success Scenario

1. El bedel solicita dar de alta un taller.
2. El sistema muestra el formulario de alta con nombre, fecha de inicio, fecha límite de inscripción y cupo.
3. El bedel ingresa el nombre, la fecha de inicio, la fecha límite de inscripción y el cupo del taller.
4. El bedel confirma el alta.
5. El sistema valida los datos ingresados.
6. El sistema da de alta el taller en estado abierto, lo deja disponible para recibir inscripciones y muestra la confirmación.

## Alternative Flows

### A1: Datos faltantes o con formato inválido

**Trigger:** Faltan datos o algún dato tiene formato inválido (step 5)  
**Flow:**

1. El sistema muestra un mensaje en español que indica qué dato falta o es inválido, sin perder los datos ingresados.
2. Use case continues at step 3.

### A2: Fecha límite de inscripción inválida

**Trigger:** La fecha límite de inscripción no es posterior a la fecha actual o es posterior a la fecha de inicio del taller (step 5)  
**Flow:**

1. El sistema muestra un mensaje en español que indica que la fecha límite de inscripción debe ser posterior a la fecha actual y no posterior a la fecha de inicio del taller, sin perder los datos ingresados.
2. Use case continues at step 3.

### A3: El bedel abandona el alta

**Trigger:** El bedel decide no dar de alta el taller (step 3)  
**Flow:**

1. El sistema descarta los datos ingresados.
2. Use case ends.

## Postconditions

### Success Postconditions

- El taller queda dado de alta en estado abierto con su nombre, fecha de inicio, fecha límite de inscripción y cupo.
- El taller puede recibir inscripciones hasta su fecha límite de inscripción inclusive.

### Failure Postconditions

- No se crea ningún taller.
- Los talleres ya existentes y sus datos no se modifican.

## Business Rules

### BR-001: Datos obligatorios

El nombre, la fecha de inicio, la fecha límite de inscripción y el cupo son obligatorios para dar de alta un taller. Las fechas se cargan con formato dd/mm/aaaa.

### BR-002: Cupo mayor que cero

El cupo es un entero mayor que cero y menor o igual a cien.

### BR-003: El taller nace abierto

Todo taller dado de alta queda en estado abierto y puede recibir inscripciones hasta su fecha límite de inscripción inclusive.

### BR-004: Fecha límite de inscripción

La fecha límite de inscripción debe ser estrictamente posterior a la fecha de alta (la fecha actual) y no posterior a la fecha de inicio del taller.
