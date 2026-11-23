package com.ejemplo.pantallasled.model;

/** Lo que el tecnico ve en cada gabinete durante la prueba de fallas. */
public enum EstadoGabinete {
    BIEN("Se ve bien"),
    APAGADO("Apagado / negro"),
    COLORES_RAROS("Colores raros o franjas");

    private final String texto;

    EstadoGabinete(String texto) {
        this.texto = texto;
    }

    public EstadoGabinete siguiente() {
        return values()[(ordinal() + 1) % values().length];
    }

    @Override
    public String toString() {
        return texto;
    }
}
