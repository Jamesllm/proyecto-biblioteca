package com.proyecto.biblioteca.exceptions;

/**
 * Dato de entrada inválido asociado a un campo concreto del formulario.
 * GlobalExceptionHandler la responde con HTTP 400 y el campo en "errores".
 */
public class DatoInvalidoException extends RuntimeException {
    private final String campo;

    public DatoInvalidoException(String campo, String mensaje) {
        super(mensaje);
        this.campo = campo;
    }

    public String getCampo() {
        return campo;
    }
}
