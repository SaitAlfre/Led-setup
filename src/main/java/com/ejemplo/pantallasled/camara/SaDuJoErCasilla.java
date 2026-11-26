package com.ejemplo.pantallasled.camara;

/**
 * Una receptora durante la numeracion: donde muestra su pedazo del video y que marca ArUco lleva.
 *
 * @param puerto  0 = puerto 1
 * @param indice  orden en el cable (0 = la primera)
 * @param idMarca numero de la marca ArUco que se dibuja en ese gabinete (unico en toda la pantalla)
 * @param x       posicion X absoluta (en el video) de su pedazo durante la numeracion
 * @param y       posicion Y absoluta
 * @param ancho   pixeles de la receptora (su carga)
 * @param alto    pixeles de la receptora
 */
public record SaDuJoErCasilla(int puerto, int indice, int idMarca, int x, int y, int ancho, int alto) {

    /** Texto que se ve en el LED, como NovaLCT: «P:01 #009». */
    public String saDuJoErEtiqueta() {
        return String.format("P:%02d #%03d", puerto + 1, indice + 1);
    }
}
