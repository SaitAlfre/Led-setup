package com.ejemplo.pantallasled.model;

/** Lo que el tecnico ve en cada gabinete durante la prueba de fallas. */
public enum SaDuJoErEstadoGabinete {
    BIEN("Se ve bien"),
    APAGADO("Apagado / negro"),
    COLORES_RAROS("Colores raros o franjas");

    private final String texto;

    SaDuJoErEstadoGabinete(String saDuJoErTexto) {
        this.texto = saDuJoErTexto;
    }

    public SaDuJoErEstadoGabinete saDuJoErSiguiente() {
        return values()[(ordinal() + 1) % values().length];
    }

    @Override
    public String toString() {
        return texto;
    }
}
