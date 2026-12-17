# Sistema de Gestión de Talleres de Extensión

Aplicación web desarrollada en **Java / Spring Boot** para la gestión integral de talleres de extensión universitaria, inscripciones de participantes y consultas administrativas por parte del bedel. El proyecto fue desarrollado siguiendo el flujo de trabajo asistido por agentes **AIUP** (*AI-Assisted Unified Process*), manteniendo trazabilidad completa entre requerimientos, casos de uso, migraciones de base de datos, código fuente y pruebas automatizadas.

---

## Stack Tecnológico

- **Lenguaje y Framework:** Java 21, Spring Boot (Spring Web MVC, Spring Data JPA)
- **Motor de Plantillas:** JTE (*Java Template Engine*)
- **Base de Datos y Migraciones:** H2 Database (en memoria/archivo) y Flyway (`V001` a `V007`)
- **Pruebas y Calidad:** JUnit 5, Spring Boot Test (`MockMvc`), Playwright (pruebas E2E en navegador), ArchUnit (reglas de arquitectura en capas) y JaCoCo (cobertura de código)
- **Build Tool:** Maven Wrapper (`./mvnw`)

---

## Instrucciones para Correr y Probar el Proyecto

### Requisitos previos
- **JDK 21** instalado y configurado en `JAVA_HOME`.
- Conexión a internet la primera vez que se ejecuten las pruebas de navegador para que Playwright descargue los binarios de Chromium (si no estuvieran cacheados).

### 1. Ejecutar la aplicación en modo desarrollo
Desde la raíz del repositorio:

```bash
./mvnw spring-boot:run
```
*(En Windows PowerShell o CMD también puede usarse `mvnw.cmd spring-boot:run`).*

Una vez iniciada, acceder desde el navegador a:
- **URL:** http://localhost:8080

### 2. Ejecutar pruebas unitarias e integración (`MockMvc` y `ArchUnit`)
```bash
./mvnw test
```

### 3. Ejecutar la suite completa (incluyendo pruebas E2E con Playwright y cobertura JaCoCo)
```bash
./mvnw verify
```
- **Reporte de cobertura JaCoCo:** se genera en `target/site/jacoco/index.html`.
- **Reporte de pruebas de integración:** se genera en `target/failsafe-reports/`.

---

## Funcionalidades Base y Extensiones Elegidas

Además de los casos de uso base del núcleo del sistema (**UC-001** Dar de alta un taller, **UC-002** Inscribir un participante, **UC-003** Cancelar una inscripción y **UC-004** Consultar inscriptos con paginación y exportación CSV), se incorporaron las siguientes extensiones funcionales:

1. **Cierre manual de inscripciones de un taller (`UC-005`):**
   - Permite al bedel cerrar anticipadamente la inscripción de un taller abierto (siempre que la fecha actual sea estrictamente anterior a la fecha límite de inscripción), conservando intactas las inscripciones vigentes existentes.

2. **Edición de datos de un taller (`UC-006`):**
   - Permite modificar el nombre, la fecha de inicio, la fecha límite de inscripción y el cupo de un taller existente, validando que el nuevo cupo nunca sea inferior a la cantidad actual de inscripciones vigentes y respetando la coherencia temporal entre fechas.

3. **Entidad `Participante` y consulta de talleres por participante (`UC-007`):**
   - Promoción de `Participante` a entidad propia identificada unívocamente por su documento (normalizando la relación 1:N con `Inscripcion`). Al inscribir (`UC-002`), si el documento ya existe se reutiliza la entidad y se actualiza su nombre en caso de diferir.
   - Nueva consulta (`UC-007`) que permite buscar un participante por documento y visualizar su historial completo de inscripciones (tanto `VIGENTE` como `CANCELADA`), ordenado por fecha de inicio del taller de más reciente a más antigua y desempatado por nombre del taller.

4. **Importación masiva de inscriptos desde CSV (`UC-008`):**
   - Permite cargar inscripciones desde archivos `.csv` soportando dos formatos distintos (CSV simple y exportación de Google Forms), validando fila por fila cupo, duplicados y formato de datos, e informando un resumen detallado con las filas aceptadas y los motivos de rechazo por fila.

---

## Decisiones de Diseño

Las decisiones arquitectónicas se encuentran documentadas en detalle en `docs/adr/` (`ADR-001` a `ADR-013`). Entre las principales se destacan:

- **Arquitectura en Capas verificada con ArchUnit (`ArquitecturaTest`):**
  - Separación estricta entre `controlador`, `servicio`, `repositorio`, `modelo` y `dto`. El dominio (`modelo`) y los objetos de transferencia (`dto`) no dependen de ninguna otra capa, evitando dependencias circulares y acoplamiento con infraestructura web o persistencia.

- **Control de concurrencia optimista (`@Version` en `Taller`):**
  - Para evitar sobreventa de cupos o inscripciones sobre un taller cerrado/editado simultáneamente por dos bedeles, `Taller` incorpora bloqueo optimista mediante campo `version`. Ante un conflicto concurrente se captura `OptimisticLockingFailureException` y se informa al usuario sin perder los datos ingresados (`ConflictoDeConcurrenciaException`, verificada en `ConcurrenciaTest`).

- **Evolución incremental de esquema con Flyway (*Expand-and-Contract*):**
  - Todos los cambios de base de datos se gestionan mediante migraciones versionadas (`V001` a `V007`). En particular, la extracción de la entidad `Participante` se realizó en tres pasos seguros: creación de tabla `participante` (`V005`), migración de datos históricos y creación de clave foránea `participante_id` (`V006`), y eliminación de columnas redundantes `nombre`/`documento` junto con restricción `NOT NULL` (`V007`).

- **Patrón *Strategy* para el parseo de archivos CSV (`UC-008`):**
  - Desacoplamiento de la lectura de archivos mediante la interfaz `EstrategiaParseoCsv` y sus implementaciones (`CsvSimpleStrategy` y `CsvGoogleFormsStrategy`), permitiendo detectar automáticamente el formato según los encabezados (`EncabezadosCsv`) y extender nuevos formatos sin modificar la lógica de negocio de `ImportacionInscriptosService`.

- **Inyección de reloj (`java.time.Clock`) para testabilidad temporal:**
  - Las validaciones dependientes de la fecha actual (apertura/cierre de inscripciones, fechas límite y edición de talleres) operan sobre un bean `Clock` inyectable, permitiendo simular distintos escenarios temporales de forma determinista en las pruebas automatizadas (`RelojTestConfig`).

- **Baja lógica mediante estados (`EstadoInscripcion`):**
  - Las inscripciones canceladas no se eliminan físicamente de la base de datos; pasan de `VIGENTE` a `CANCELADA` para conservar constancia histórica en consultas por taller (`UC-004`) y por participante (`UC-007`), liberando inmediatamente el lugar en el cupo del taller.

---

## Estructura del Repositorio

```text
├── docs/                  # Visión, requerimientos, glosario, modelo de entidades, ADRs y casos de uso (UC-001..UC-008)
├── registro/              # Trazabilidad y logs de ejecución de los agentes AIUP
├── src/
│   ├── main/
│   │   ├── java/edu/unam/talleres/
│   │   │   ├── controlador/   # Controladores Spring MVC
│   │   │   ├── dto/           # Formularios y vistas de datos
│   │   │   ├── modelo/        # Entidades JPA, enums y excepciones de dominio
│   │   │   ├── repositorio/   # Repositorios Spring Data JPA
│   │   │   └── servicio/      # Lógica de negocio y estrategias de parseo
│   │   ├── jte/               # Vistas HTML renderizadas con JTE
│   │   └── resources/
│   │       └── db/migration/  # Scripts SQL de Flyway (V001..V007)
│   └── test/                  # Tests de arquitectura, dominio, concurrencia, MockMvc y Playwright
└── pom.xml                    # Configuración de Maven, dependencias y plugins (JaCoCo, Failsafe, JTE)
```

---

## Integrantes del Grupo
- Da Rosa Jesica Micaela
- De los Santos Fabrizzio Rafael
- Gomez Pineda Gonzalo Ariel
- Grabovieski Matías Alejandro
- Rodriguez Jonathan Sebastian
