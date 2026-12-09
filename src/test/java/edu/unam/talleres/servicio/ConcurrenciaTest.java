package edu.unam.talleres.servicio;

import java.time.LocalDate;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import java.time.Clock;
import edu.unam.talleres.RelojTestConfig;
import org.springframework.context.annotation.Import;

import edu.unam.talleres.modelo.InscripcionException;
import edu.unam.talleres.modelo.TallerException;

import edu.unam.talleres.modelo.ConflictoDeConcurrenciaException;
import edu.unam.talleres.modelo.EstadoInscripcion;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.fail;

@SpringBootTest
@Import(RelojTestConfig.class)
class ConcurrenciaTest {

    private static final int MAX_INTENTOS = 30;

    @Autowired
    private InscripcionService inscripciones;

    @Autowired
    private CancelacionService cancelaciones;

    @Autowired
    private TallerService talleres;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private Clock clock;

    @BeforeEach
    void limpiarBase() {
        jdbc.update("delete from inscripcion");
        jdbc.update("delete from participante");
        jdbc.update("delete from taller");
    }

    @Test
    void dosInscripcionesSimultaneasSobreElMismoTallerLanzanConflictoDeDominio() throws Exception {
        ConflictoDeConcurrenciaException conflicto = null;
        int exitosEnColision = 0;
        long tallerDeColision = 0;

        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            for (int intento = 0; intento < MAX_INTENTOS && conflicto == null; intento++) {
                long tallerId = crearTaller("Taller Inscripción " + intento, 10);
                CyclicBarrier barrera = new CyclicBarrier(2);

                Callable<Throwable> primera = () -> {
                    barrera.await(5, TimeUnit.SECONDS);
                    try {
                        inscripciones.inscribir(tallerId, "Ana Gomez", "11111111");
                        return null;
                    } catch (Throwable ex) {
                        return ex;
                    }
                };

                Callable<Throwable> segunda = () -> {
                    barrera.await(5, TimeUnit.SECONDS);
                    try {
                        inscripciones.inscribir(tallerId, "Juan Perez", "22222222");
                        return null;
                    } catch (Throwable ex) {
                        return ex;
                    }
                };

                Future<Throwable> f1 = pool.submit(primera);
                Future<Throwable> f2 = pool.submit(segunda);

                Throwable[] resultados = {
                    f1.get(10, TimeUnit.SECONDS),
                    f2.get(10, TimeUnit.SECONDS)
                };

                int exitos = 0;
                for (Throwable error : resultados) {
                    if (error == null) {
                        exitos++;
                    } else if (error instanceof ConflictoDeConcurrenciaException ex) {
                        conflicto = ex;
                    } else {
                        fail("Se esperaba ConflictoDeConcurrenciaException, pero llegó: "
                                + error.getClass().getName(), error);
                    }
                }

                if (conflicto != null) {
                    exitosEnColision = exitos;
                    tallerDeColision = tallerId;
                }
            }
        }

        assertNotNull(conflicto, "No se provocó el conflicto de concurrencia optimista");
        assertEquals(1, exitosEnColision, "Una de las dos inscripciones debe confirmar");
        assertInstanceOf(OptimisticLockingFailureException.class, conflicto.getCause());
        assertEquals(1, contarVigentes(tallerDeColision),
                "La inscripción que falló no debe quedar persistida");
    }

    @Test
    void dosCancelacionesSimultaneasSobreElMismoTallerLanzanConflictoDeDominio() throws Exception {
        ConflictoDeConcurrenciaException conflicto = null;
        int exitosEnColision = 0;
        long tallerDeColision = 0;

        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            for (int intento = 0; intento < MAX_INTENTOS && conflicto == null; intento++) {
                long tallerId = crearTaller("Taller Cancelación " + intento, 10);
                long primeraId = crearInscripcion(tallerId, "Ana Gomez", "11111111");
                long segundaId = crearInscripcion(tallerId, "Juan Perez", "22222222");
                CyclicBarrier barrera = new CyclicBarrier(2);

                Callable<Throwable> primera = () -> {
                    barrera.await(5, TimeUnit.SECONDS);
                    try {
                        cancelaciones.cancelar(primeraId);
                        return null;
                    } catch (Throwable ex) {
                        return ex;
                    }
                };

                Callable<Throwable> segunda = () -> {
                    barrera.await(5, TimeUnit.SECONDS);
                    try {
                        cancelaciones.cancelar(segundaId);
                        return null;
                    } catch (Throwable ex) {
                        return ex;
                    }
                };

                Future<Throwable> f1 = pool.submit(primera);
                Future<Throwable> f2 = pool.submit(segunda);

                Throwable[] resultados = {
                    f1.get(10, TimeUnit.SECONDS),
                    f2.get(10, TimeUnit.SECONDS)
                };

                int exitos = 0;
                for (Throwable error : resultados) {
                    if (error == null) {
                        exitos++;
                    } else if (error instanceof ConflictoDeConcurrenciaException ex) {
                        conflicto = ex;
                    } else {
                        fail("Se esperaba ConflictoDeConcurrenciaException, pero llegó: "
                                + error.getClass().getName(), error);
                    }
                }

                if (conflicto != null) {
                    exitosEnColision = exitos;
                    tallerDeColision = tallerId;
                }
            }
        }

        assertNotNull(conflicto, "No se provocó el conflicto de concurrencia optimista");
        assertEquals(1, exitosEnColision, "Una de las dos cancelaciones debe confirmar");
        assertInstanceOf(OptimisticLockingFailureException.class, conflicto.getCause());
        assertEquals(1, contarVigentes(tallerDeColision),
                "La cancelación que falló no debe haber modificado la inscripción");
    }

    // UC-006 A4 y BR-004
    @Test
    void edicionEInscripcionSimultaneasNoDebenSuperarElCupo()
            throws Exception {

        LocalDate hoy = LocalDate.now(clock);

        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            for (int intento = 0; intento < MAX_INTENTOS; intento++) {

                long tallerId = crearTaller(
                        "Taller Edición " + intento, 2);

                crearInscripcion(tallerId, "Ana Gomez", "11111111");

                long version = jdbc.queryForObject(
                        "select version from taller where id = ?",
                        Long.class, tallerId);

                CyclicBarrier barrera = new CyclicBarrier(2);

                Callable<Throwable> edicion = () -> {
                    barrera.await(5, TimeUnit.SECONDS);
                    try {
                        talleres.editar(tallerId, version,
                                "Taller editado",
                                hoy.plusDays(10),
                                hoy.plusDays(5), 1);
                        return null;
                    } catch (Throwable ex) {
                        return ex;
                    }
                };

                Callable<Throwable> inscripcion = () -> {
                    barrera.await(5, TimeUnit.SECONDS);
                    try {
                        inscripciones.inscribir(tallerId,
                                "Juan Perez", "22222222");
                        return null;
                    } catch (Throwable ex) {
                        return ex;
                    }
                };

                Future<Throwable> f1 = pool.submit(edicion);
                Future<Throwable> f2 = pool.submit(inscripcion);

                Throwable errorEdicion =
                        f1.get(10, TimeUnit.SECONDS);

                Throwable errorInscripcion =
                        f2.get(10, TimeUnit.SECONDS);

                int exitos = (errorEdicion == null ? 1 : 0)
                        + (errorInscripcion == null ? 1 : 0);

                assertEquals(1, exitos,
                        "Solo una operación debe confirmar");

                int cupo = jdbc.queryForObject(
                        "select cupo from taller where id = ?",
                        Integer.class, tallerId);

                int vigentes = contarVigentes(tallerId);

                if (errorEdicion == null) {
                    assertEquals(1, cupo);
                    assertEquals(1, vigentes);

                    if (!(errorInscripcion
                            instanceof ConflictoDeConcurrenciaException)) {
                        assertInstanceOf(InscripcionException.class,
                                errorInscripcion);
                    }
                } else {
                    assertEquals(2, cupo);
                    assertEquals(2, vigentes);

                    if (!(errorEdicion
                            instanceof ConflictoDeConcurrenciaException)) {
                        assertInstanceOf(TallerException.class,
                                errorEdicion);
                    }
                }

                Throwable conflicto = errorEdicion != null
                        ? errorEdicion : errorInscripcion;

                if (conflicto instanceof ConflictoDeConcurrenciaException
                        && conflicto.getCause()
                            instanceof OptimisticLockingFailureException) {
                    return;
                }
            }
        }

        fail("No se provocó un conflicto real de concurrencia optimista");
    }

   private long crearTaller(String nombre, int cupo) {
        LocalDate hoy = LocalDate.now(clock);

        jdbc.update("insert into taller (nombre, fecha, fecha_limite_inscripcion, cupo, version) "
                        + "values (?, ?, ?, ?, 0)",
                nombre, hoy.plusDays(10), hoy.plusDays(5), cupo);

        return jdbc.queryForObject("select id from taller where nombre = ?", Long.class, nombre);
    }

    private long crearInscripcion(long tallerId, String nombre, String documento) {
        jdbc.update("insert into participante (nombre, documento) values (?, ?)",
                nombre, documento);
        Long participanteId = jdbc.queryForObject(
                "select id from participante where documento = ?", Long.class, documento);
        jdbc.update("insert into inscripcion (taller_id, participante_id, estado) "
                        + "values (?, ?, ?)",
                tallerId, participanteId, EstadoInscripcion.VIGENTE.name());
        return jdbc.queryForObject(
                "select id from inscripcion where taller_id = ? and participante_id = ?",
                Long.class, tallerId, participanteId);
    }

    private int contarVigentes(long tallerId) {
        Integer total = jdbc.queryForObject(
                "select count(*) from inscripcion where taller_id = ? and estado = ?",
                Integer.class, tallerId, EstadoInscripcion.VIGENTE.name());
        return total == null ? 0 : total;
    }
}