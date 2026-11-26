package com.ejemplo.pantallasled.service;

import com.ejemplo.pantallasled.model.SaDuJoErEsquina;
import com.ejemplo.pantallasled.model.SaDuJoErGabinete;
import com.ejemplo.pantallasled.model.SaDuJoErSentidoCableado;

import java.util.ArrayList;
import java.util.List;

/**
 * Calcula el recorrido en zigzag del cable de red y reparte los gabinetes entre los puertos.
 *
 * <p>Reglas que usa un tecnico en obra:
 * <ul>
 *   <li>Cada puerto toma lineas completas (columnas o filas) siempre que entren, asi el cable
 *       no queda cortado a la mitad de una columna.</li>
 *   <li>La carga se reparte parejo: si sobran puertos no se llena uno y se deja el otro casi vacio.</li>
 *   <li>Cada puerto vuelve a empezar desde la esquina de inicio (los cables suben todos del mismo lado).</li>
 *   <li>Si una sola linea no entra en un puerto, se corta el zigzag cada N gabinetes.</li>
 * </ul>
 */
public final class SaDuJoErRecorridoCableado {

    private SaDuJoErRecorridoCableado() {
    }

    public static List<SaDuJoErGabinete> saDuJoErCalcular(int saDuJoErColumnas, int saDuJoErFilas, int saDuJoErPxX, int saDuJoErPxY,
                                          SaDuJoErSentidoCableado saDuJoErSentido, SaDuJoErEsquina saDuJoErEsquina,
                                          int saDuJoErMaxGabinetesPorPuerto) {
        boolean saDuJoErVertical = saDuJoErSentido == SaDuJoErSentidoCableado.VERTICAL;
        int saDuJoErLineas = saDuJoErVertical ? saDuJoErColumnas : saDuJoErFilas;
        int saDuJoErLargo = saDuJoErVertical ? saDuJoErFilas : saDuJoErColumnas;
        int saDuJoErTotal = saDuJoErColumnas * saDuJoErFilas;
        int saDuJoErCapacidad = Math.max(1, saDuJoErMaxGabinetesPorPuerto);

        List<SaDuJoErGabinete> saDuJoErRecorrido = new ArrayList<>(saDuJoErTotal);
        int saDuJoErLineasPorPuertoMax = saDuJoErCapacidad / saDuJoErLargo;

        if (saDuJoErLineasPorPuertoMax >= 1) {
            int saDuJoErPuertos = saDuJoErDivArriba(saDuJoErLineas, saDuJoErLineasPorPuertoMax);
            int saDuJoErLineasPorPuerto = saDuJoErDivArriba(saDuJoErLineas, saDuJoErPuertos);
            for (int saDuJoErL = 0; saDuJoErL < saDuJoErLineas; saDuJoErL++) {
                int saDuJoErPuerto = saDuJoErL / saDuJoErLineasPorPuerto + 1;
                int saDuJoErLineaLocal = saDuJoErL % saDuJoErLineasPorPuerto;
                boolean saDuJoErIda = saDuJoErLineaLocal % 2 == 0;
                for (int saDuJoErP = 0; saDuJoErP < saDuJoErLargo; saDuJoErP++) {
                    int saDuJoErOrden = saDuJoErLineaLocal * saDuJoErLargo + saDuJoErP + 1;
                    saDuJoErRecorrido.add(saDuJoErCrear(saDuJoErL, saDuJoErIda ? saDuJoErP : saDuJoErLargo - 1 - saDuJoErP, saDuJoErColumnas, saDuJoErFilas, saDuJoErPxX, saDuJoErPxY,
                            saDuJoErVertical, saDuJoErEsquina, saDuJoErPuerto, saDuJoErOrden));
                }
            }
        } else {
            // Una sola linea supera el puerto: zigzag global cortado en partes iguales.
            int saDuJoErPuertos = saDuJoErDivArriba(saDuJoErTotal, saDuJoErCapacidad);
            int saDuJoErPorPuerto = saDuJoErDivArriba(saDuJoErTotal, saDuJoErPuertos);
            int saDuJoErI = 0;
            for (int saDuJoErL = 0; saDuJoErL < saDuJoErLineas; saDuJoErL++) {
                boolean saDuJoErIda = saDuJoErL % 2 == 0;
                for (int saDuJoErP = 0; saDuJoErP < saDuJoErLargo; saDuJoErP++, saDuJoErI++) {
                    saDuJoErRecorrido.add(saDuJoErCrear(saDuJoErL, saDuJoErIda ? saDuJoErP : saDuJoErLargo - 1 - saDuJoErP, saDuJoErColumnas, saDuJoErFilas, saDuJoErPxX, saDuJoErPxY,
                            saDuJoErVertical, saDuJoErEsquina, saDuJoErI / saDuJoErPorPuerto + 1, saDuJoErI % saDuJoErPorPuerto + 1));
                }
            }
        }
        return saDuJoErRecorrido;
    }

    private static SaDuJoErGabinete saDuJoErCrear(int saDuJoErLinea, int saDuJoErPos, int saDuJoErColumnas, int saDuJoErFilas, int saDuJoErPxX, int saDuJoErPxY,
                                  boolean saDuJoErVertical, SaDuJoErEsquina saDuJoErEsquina, int saDuJoErPuerto, int saDuJoErOrden) {
        int saDuJoErCol;
        int saDuJoErFila;
        if (saDuJoErVertical) {
            saDuJoErCol = saDuJoErEsquina.saDuJoErEsIzquierda() ? saDuJoErLinea : saDuJoErColumnas - 1 - saDuJoErLinea;
            saDuJoErFila = saDuJoErEsquina.saDuJoErEsAbajo() ? saDuJoErFilas - 1 - saDuJoErPos : saDuJoErPos;
        } else {
            saDuJoErFila = saDuJoErEsquina.saDuJoErEsAbajo() ? saDuJoErFilas - 1 - saDuJoErLinea : saDuJoErLinea;
            saDuJoErCol = saDuJoErEsquina.saDuJoErEsIzquierda() ? saDuJoErPos : saDuJoErColumnas - 1 - saDuJoErPos;
        }
        return new SaDuJoErGabinete(saDuJoErCol, saDuJoErFila, saDuJoErPuerto, saDuJoErOrden, saDuJoErCol * saDuJoErPxX, saDuJoErFila * saDuJoErPxY, saDuJoErPxX, saDuJoErPxY);
    }

    static int saDuJoErDivArriba(int saDuJoErA, int saDuJoErB) {
        return (saDuJoErA + saDuJoErB - 1) / saDuJoErB;
    }
}
