package com.ejemplo.pantallasled.model;

/** Esquina donde entra el primer cable, vista desde el FRENTE de la pantalla (como en NovaLCT). */
public enum Esquina {
    ABAJO_IZQUIERDA("Abajo a la izquierda", true, true),
    ABAJO_DERECHA("Abajo a la derecha", true, false),
    ARRIBA_IZQUIERDA("Arriba a la izquierda", false, true),
    ARRIBA_DERECHA("Arriba a la derecha", false, false);

    private final String texto;
    private final boolean abajo;
    private final boolean izquierda;

    Esquina(String texto, boolean abajo, boolean izquierda) {
        this.texto = texto;
        this.abajo = abajo;
        this.izquierda = izquierda;
    }

    public boolean esAbajo() {
        return abajo;
    }

    public boolean esIzquierda() {
        return izquierda;
    }

    @Override
    public String toString() {
        return texto;
    }
}
