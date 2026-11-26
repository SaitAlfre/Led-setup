package com.ejemplo.pantallasled.model;

/** Esquina donde entra el primer cable, vista desde el FRENTE de la pantalla (como en NovaLCT). */
public enum SaDuJoErEsquina {
    ABAJO_IZQUIERDA("Abajo a la izquierda", true, true),
    ABAJO_DERECHA("Abajo a la derecha", true, false),
    ARRIBA_IZQUIERDA("Arriba a la izquierda", false, true),
    ARRIBA_DERECHA("Arriba a la derecha", false, false);

    private final String texto;
    private final boolean abajo;
    private final boolean izquierda;

    SaDuJoErEsquina(String saDuJoErTexto, boolean saDuJoErAbajo, boolean saDuJoErIzquierda) {
        this.texto = saDuJoErTexto;
        this.abajo = saDuJoErAbajo;
        this.izquierda = saDuJoErIzquierda;
    }

    public boolean saDuJoErEsAbajo() {
        return abajo;
    }

    public boolean saDuJoErEsIzquierda() {
        return izquierda;
    }

    @Override
    public String toString() {
        return texto;
    }
}
