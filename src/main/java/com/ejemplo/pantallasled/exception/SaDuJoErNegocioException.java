package com.ejemplo.pantallasled.exception;

/** Error de una regla de negocio; su mensaje se muestra tal cual al usuario. */
public class SaDuJoErNegocioException extends RuntimeException {
    public SaDuJoErNegocioException(String saDuJoErMensaje) {
        super(saDuJoErMensaje);
    }
}
