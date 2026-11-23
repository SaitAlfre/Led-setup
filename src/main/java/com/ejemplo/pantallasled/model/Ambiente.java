package com.ejemplo.pantallasled.model;

public enum Ambiente {
    INTERIOR("Interior"),
    EXTERIOR("Exterior");

    private final String texto;

    Ambiente(String texto) {
        this.texto = texto;
    }

    @Override
    public String toString() {
        return texto;
    }
}
