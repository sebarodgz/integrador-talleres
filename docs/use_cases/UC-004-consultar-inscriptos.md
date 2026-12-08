# Use Case: Consultar inscriptos

## Overview

**Use Case ID:** UC-004  
**Use Case Name:** Consultar inscriptos  
**Primary Actor:** Bedel  
**Goal:** Conocer los inscriptos vigentes que cumplen los filtros de taller y de rango de fecha de inicio, para saber quién sigue inscripto  
**Trigger:** El bedel solicita consultar los inscriptos  
**Status:** Approved  

**Requirements:** [FR-004, FR-007, FR-008, FR-009, NFR-001, NFR-002, C-001, C-002, C-003, C-004](../requirements.md)

## Preconditions

_Ninguna — el bedel puede consultar en cualquier momento; si no hay talleres o no hay coincidencias, la consulta devuelve un listado vacío._

## Main Success Scenario

1. El bedel solicita consultar los inscriptos.
2. El sistema muestra el formulario de consulta con el taller, el desde y el hasta.
3. El bedel elige un taller o deja la consulta sin taller para abarcar todos, e ingresa, si lo desea, el desde y el hasta de la fecha de inicio de los talleres.
4. El bedel confirma la consulta.
5. El sistema valida que las fechas tengan un formato válido y que el desde no sea posterior al hasta.
6. El sistema muestra la primera página de los inscriptos vigentes que cumplen los filtros, con el taller, el nombre y el documento.
7. El bedel recorre las páginas de resultados.
8. El sistema muestra la página elegida conservando los filtros.
9. El bedel conoce los inscriptos vigentes que cumplen los filtros aplicados.

## Alternative Flows

### A1: Rango de fechas inválido

**Trigger:** Alguna fecha no es válida o el desde es posterior al hasta (step 5)  
**Flow:**

1. El sistema muestra un mensaje en español que indica que el rango de fechas es inválido, sin perder los filtros ingresados.
2. Use case continues at step 3.

### A2: Sin inscriptos para los filtros

**Trigger:** Ningún inscripto vigente cumple los filtros aplicados (step 6)  
**Flow:**

1. El sistema muestra un mensaje en español que indica que no hay inscriptos vigentes para los filtros aplicados.
2. Use case ends.

### A3: El bedel abandona la consulta

**Trigger:** El bedel abandona el formulario sin confirmar la consulta (step 3)  
**Flow:**

1. El sistema descarta la consulta.
2. Use case ends.

### A4: El bedel descarga el listado en CSV

**Trigger:** El bedel solicita descargar el listado en CSV en lugar de recorrer las páginas (step 7)  
**Flow:**

1. El sistema entrega el listado en CSV con todos los inscriptos vigentes que cumplen los filtros, no solo los de la página visible.
2. Use case ends.

## Postconditions

### Success Postconditions

- El bedel conoce los inscriptos vigentes que cumplen los filtros aplicados.
- El listado y su descarga en CSV se obtienen sin modificar los datos de talleres ni de inscripciones.

### Failure Postconditions

- No se crea, modifica ni elimina ningún dato.
- Las inscripciones y los talleres conservan su estado.

## Business Rules

### BR-001: Solo vigentes

La consulta muestra únicamente las inscripciones en estado vigente. Las canceladas no aparecen.

### BR-002: Datos mostrados

De cada inscripto vigente se muestran el taller, el nombre y el documento.

### BR-003: Filtro por taller

Si el bedel elige un taller, la consulta se limita a ese taller. Si no elige ninguno, abarca todos los talleres.

### BR-004: Filtro por fecha de inicio

El rango se aplica sobre la fecha de inicio del taller y sus extremos son inclusivos. Si el bedel no ingresa el desde, no hay límite inferior; si no ingresa el hasta, no hay límite superior. El desde no puede ser posterior al hasta.

### BR-005: Paginación

Los resultados se muestran paginados de a diez inscriptos. Al cambiar de página se conservan el taller y el rango de fechas elegidos.

### BR-006: Descarga en CSV

La descarga incluye todos los inscriptos vigentes que cumplen los filtros, no solo los de la página visible, con las mismas columnas del listado. La descarga no modifica los datos.
