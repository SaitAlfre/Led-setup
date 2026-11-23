package com.ejemplo.pantallasled.service;

import com.ejemplo.pantallasled.model.Gabinete;
import com.ejemplo.pantallasled.model.Pieza;

import java.util.ArrayList;
import java.util.List;

/**
 * Recorrido del cable en una pantalla armada por piezas (lingotes, pantalla general, formas).
 *
 * <p>Dentro de cada pieza el cable hace zigzag desde su esquina de entrada (asi la app sabe cuando
 * sube y cuando baja). Las piezas se recorren en el orden de la lista, como en el dibujo del tecnico:
 * PC → lingote derecho → pantalla general → lingote izquierdo.
 *
 * <p>Reparto entre puertos: se ponen piezas COMPLETAS en un puerto mientras entren; si la siguiente
 * no entra, empieza un puerto nuevo en esa pieza (asi ninguna pieza queda partida). Solo si una
 * pieza sola supera un puerto se corta en partes iguales.
 */
public final class RecorridoPiezas {

    private RecorridoPiezas() {
    }

    public static List<Gabinete> calcular(List<Pieza> piezas, int pxX, int pxY, int maxGabinetesPorPuerto) {
        int max = Math.max(1, maxGabinetesPorPuerto);
        List<Gabinete> recorrido = new ArrayList<>();
        int puerto = 1;
        int carga = 0;
        for (Pieza pz : piezas) {
            if (pz.getAncho() < 1 || pz.getAlto() < 1) {
                continue;
            }
            // zigzag local de la pieza (sin limite de puerto) y luego se pasa a la cuadricula comun
            List<Gabinete> local = RecorridoCableado.calcular(pz.getAncho(), pz.getAlto(), pxX, pxY,
                    pz.getSentido(), pz.getEntrada(), Integer.MAX_VALUE);
            int n = local.size();
            List<List<Gabinete>> tramos = new ArrayList<>();
            if (n <= max) {
                if (carga > 0 && carga + n > max) {
                    puerto++;
                    carga = 0;
                }
                tramos.add(local);
            } else {
                if (carga > 0) {
                    puerto++;
                    carga = 0;
                }
                int partes = RecorridoCableado.divArriba(n, max);
                int porParte = RecorridoCableado.divArriba(n, partes);
                for (int i = 0; i < n; i += porParte) {
                    tramos.add(local.subList(i, Math.min(n, i + porParte)));
                }
            }
            for (int t = 0; t < tramos.size(); t++) {
                if (t > 0) {
                    puerto++;
                    carga = 0;
                }
                for (Gabinete g : tramos.get(t)) {
                    int col = pz.getColumna() + g.columna();
                    int fila = pz.getFila() + g.fila();
                    carga++;
                    recorrido.add(new Gabinete(col, fila, puerto, carga, col * pxX, fila * pxY, pxX, pxY, pz.getNombre()));
                }
            }
        }
        return recorrido;
    }
}
