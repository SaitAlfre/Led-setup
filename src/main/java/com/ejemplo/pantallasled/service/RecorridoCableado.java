package com.ejemplo.pantallasled.service;

import com.ejemplo.pantallasled.model.Esquina;
import com.ejemplo.pantallasled.model.Gabinete;
import com.ejemplo.pantallasled.model.SentidoCableado;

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
public final class RecorridoCableado {

    private RecorridoCableado() {
    }

    public static List<Gabinete> calcular(int columnas, int filas, int pxX, int pxY,
                                          SentidoCableado sentido, Esquina esquina,
                                          int maxGabinetesPorPuerto) {
        boolean vertical = sentido == SentidoCableado.VERTICAL;
        int lineas = vertical ? columnas : filas;
        int largo = vertical ? filas : columnas;
        int total = columnas * filas;
        int capacidad = Math.max(1, maxGabinetesPorPuerto);

        List<Gabinete> recorrido = new ArrayList<>(total);
        int lineasPorPuertoMax = capacidad / largo;

        if (lineasPorPuertoMax >= 1) {
            int puertos = divArriba(lineas, lineasPorPuertoMax);
            int lineasPorPuerto = divArriba(lineas, puertos);
            for (int l = 0; l < lineas; l++) {
                int puerto = l / lineasPorPuerto + 1;
                int lineaLocal = l % lineasPorPuerto;
                boolean ida = lineaLocal % 2 == 0;
                for (int p = 0; p < largo; p++) {
                    int orden = lineaLocal * largo + p + 1;
                    recorrido.add(crear(l, ida ? p : largo - 1 - p, columnas, filas, pxX, pxY,
                            vertical, esquina, puerto, orden));
                }
            }
        } else {
            // Una sola linea supera el puerto: zigzag global cortado en partes iguales.
            int puertos = divArriba(total, capacidad);
            int porPuerto = divArriba(total, puertos);
            int i = 0;
            for (int l = 0; l < lineas; l++) {
                boolean ida = l % 2 == 0;
                for (int p = 0; p < largo; p++, i++) {
                    recorrido.add(crear(l, ida ? p : largo - 1 - p, columnas, filas, pxX, pxY,
                            vertical, esquina, i / porPuerto + 1, i % porPuerto + 1));
                }
            }
        }
        return recorrido;
    }

    private static Gabinete crear(int linea, int pos, int columnas, int filas, int pxX, int pxY,
                                  boolean vertical, Esquina esquina, int puerto, int orden) {
        int col;
        int fila;
        if (vertical) {
            col = esquina.esIzquierda() ? linea : columnas - 1 - linea;
            fila = esquina.esAbajo() ? filas - 1 - pos : pos;
        } else {
            fila = esquina.esAbajo() ? filas - 1 - linea : linea;
            col = esquina.esIzquierda() ? pos : columnas - 1 - pos;
        }
        return new Gabinete(col, fila, puerto, orden, col * pxX, fila * pxY, pxX, pxY);
    }

    static int divArriba(int a, int b) {
        return (a + b - 1) / b;
    }
}
