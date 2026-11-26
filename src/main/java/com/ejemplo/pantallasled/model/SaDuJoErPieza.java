package com.ejemplo.pantallasled.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import lombok.*;

/**
 * Una parte de una pantalla armada por piezas: la pantalla general, un lingote, un brazo de una V...
 * Se mide en gabinetes y se ubica en una cuadricula comun (columna 0, fila 0 = arriba a la izquierda,
 * vista de frente). El orden de las piezas en la lista es el orden en que pasa el cable.
 */
@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder(toBuilder = true)
@EqualsAndHashCode
public class SaDuJoErPieza {

    @Column(length = 30)
    private String nombre;

    /** Posicion de la esquina superior izquierda, en gabinetes. */
    private int columna;
    private int fila;

    /** Tamano en gabinetes. */
    private int ancho;
    private int alto;

    /** Esquina por donde entra el cable a esta pieza (vista de frente). */
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private SaDuJoErEsquina entrada;

    @Enumerated(EnumType.STRING)
    @Column(length = 12)
    private SaDuJoErSentidoCableado sentido;

    public boolean saDuJoErContiene(int saDuJoErCol, int saDuJoErF) {
        return saDuJoErCol >= columna && saDuJoErCol < columna + ancho && saDuJoErF >= fila && saDuJoErF < fila + alto;
    }

    public int saDuJoErGabinetes() {
        return ancho * alto;
    }

    @Override
    public String toString() {
        return nombre + " (" + ancho + "x" + alto + ")";
    }
}
