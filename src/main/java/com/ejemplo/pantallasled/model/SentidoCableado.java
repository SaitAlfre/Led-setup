package com.ejemplo.pantallasled.model;

/** Como avanza el cable de red de un gabinete al siguiente. */
public enum SentidoCableado {
    VERTICAL("Por columnas (zigzag vertical)"),
    HORIZONTAL("Por filas (zigzag horizontal)");

    private final String texto;

    SentidoCableado(String texto) {
        this.texto = texto;
    }

    @Override
    public String toString() {
        return texto;
    }
}
