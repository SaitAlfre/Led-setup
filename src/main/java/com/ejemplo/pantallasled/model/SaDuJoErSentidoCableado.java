package com.ejemplo.pantallasled.model;

/** Como avanza el cable de red de un gabinete al siguiente. */
public enum SaDuJoErSentidoCableado {
    VERTICAL("Por columnas (zigzag vertical)"),
    HORIZONTAL("Por filas (zigzag horizontal)");

    private final String texto;

    SaDuJoErSentidoCableado(String saDuJoErTexto) {
        this.texto = saDuJoErTexto;
    }

    @Override
    public String toString() {
        return texto;
    }
}
