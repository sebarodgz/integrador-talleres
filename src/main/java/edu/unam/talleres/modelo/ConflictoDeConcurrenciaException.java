package edu.unam.talleres.modelo;

public class ConflictoDeConcurrenciaException extends RuntimeException {

    public ConflictoDeConcurrenciaException(String message) {
        super(message);
    }

    public ConflictoDeConcurrenciaException(String message, Throwable cause) {
        super(message, cause);
    }
}
