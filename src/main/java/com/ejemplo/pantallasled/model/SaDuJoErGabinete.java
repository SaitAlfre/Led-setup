package com.ejemplo.pantallasled.model;

/**
 * Un gabinete dentro de la pantalla, en el orden en que lo recorre el cable.
 *
 * @param columna 0 = columna izquierda vista desde el frente
 * @param fila    0 = fila de arriba
 * @param puerto  puerto de la emisora (empieza en 1)
 * @param orden   posicion dentro del cable de ese puerto (empieza en 1)
 * @param x       inicio X en pixeles (lo que pide NovaLCT)
 * @param y       inicio Y en pixeles
 * @param pieza   nombre de la pieza (lingote, pantalla general...) o null si es un rectangulo
 */
public record SaDuJoErGabinete(int columna, int fila, int puerto, int orden,
                       int x, int y, int anchoPx, int altoPx, String pieza) {

    public SaDuJoErGabinete(int saDuJoErColumna, int saDuJoErFila, int saDuJoErPuerto, int saDuJoErOrden, int saDuJoErX, int saDuJoErY, int saDuJoErAnchoPx, int saDuJoErAltoPx) {
        this(saDuJoErColumna, saDuJoErFila, saDuJoErPuerto, saDuJoErOrden, saDuJoErX, saDuJoErY, saDuJoErAnchoPx, saDuJoErAltoPx, null);
    }

    /** Etiqueta con el nombre de la pieza, si la pantalla esta armada por piezas. */
    public String saDuJoErUbicacion() {
        return (pieza == null ? "" : pieza + ", ") + "col " + (columna + 1) + ", fila " + (fila + 1);
    }

    public String saDuJoErEtiqueta() {
        return "P" + puerto + "-" + orden;
    }
}
