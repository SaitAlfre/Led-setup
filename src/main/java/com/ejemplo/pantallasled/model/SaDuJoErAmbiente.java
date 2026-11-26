package com.ejemplo.pantallasled.model;

public enum SaDuJoErAmbiente {
    INTERIOR("Interior"),
    EXTERIOR("Exterior");

    private final String texto;

    SaDuJoErAmbiente(String saDuJoErTexto) {
        this.texto = saDuJoErTexto;
    }

    @Override
    public String toString() {
        return texto;
    }
}
