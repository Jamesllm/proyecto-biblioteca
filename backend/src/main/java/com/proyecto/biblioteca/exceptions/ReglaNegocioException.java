package com.proyecto.biblioteca.exceptions;

/**
 * Operación rechazada por una regla de negocio (duplicados, registros relacionados, etc.).
 * GlobalExceptionHandler la responde con HTTP 409 Conflict.
 */
public class ReglaNegocioException extends RuntimeException {
    public ReglaNegocioException(String mensaje) {
        super(mensaje);
    }
}
