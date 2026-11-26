package com.ejemplo.pantallasled.service;

import com.ejemplo.pantallasled.model.SaDuJoErGabinete;
import com.ejemplo.pantallasled.model.SaDuJoErPieza;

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
public final class SaDuJoErRecorridoPiezas {

    private SaDuJoErRecorridoPiezas() {
    }

    public static List<SaDuJoErGabinete> saDuJoErCalcular(List<SaDuJoErPieza> saDuJoErPiezas, int saDuJoErPxX, int saDuJoErPxY, int saDuJoErMaxGabinetesPorPuerto) {
        int saDuJoErMax = Math.max(1, saDuJoErMaxGabinetesPorPuerto);
        List<SaDuJoErGabinete> saDuJoErRecorrido = new ArrayList<>();
        int saDuJoErPuerto = 1;
        int saDuJoErCarga = 0;
        for (SaDuJoErPieza saDuJoErPz : saDuJoErPiezas) {
            if (saDuJoErPz.getAncho() < 1 || saDuJoErPz.getAlto() < 1) {
                continue;
            }
            // zigzag local de la pieza (sin limite de puerto) y luego se pasa a la cuadricula comun
            List<SaDuJoErGabinete> saDuJoErLocal = SaDuJoErRecorridoCableado.saDuJoErCalcular(saDuJoErPz.getAncho(), saDuJoErPz.getAlto(), saDuJoErPxX, saDuJoErPxY,
                    saDuJoErPz.getSentido(), saDuJoErPz.getEntrada(), Integer.MAX_VALUE);
            int saDuJoErN = saDuJoErLocal.size();
            List<List<SaDuJoErGabinete>> saDuJoErTramos = new ArrayList<>();
            if (saDuJoErN <= saDuJoErMax) {
                if (saDuJoErCarga > 0 && saDuJoErCarga + saDuJoErN > saDuJoErMax) {
                    saDuJoErPuerto++;
                    saDuJoErCarga = 0;
                }
                saDuJoErTramos.add(saDuJoErLocal);
            } else {
                if (saDuJoErCarga > 0) {
                    saDuJoErPuerto++;
                    saDuJoErCarga = 0;
                }
                int saDuJoErPartes = SaDuJoErRecorridoCableado.saDuJoErDivArriba(saDuJoErN, saDuJoErMax);
                int saDuJoErPorParte = SaDuJoErRecorridoCableado.saDuJoErDivArriba(saDuJoErN, saDuJoErPartes);
                for (int saDuJoErI = 0; saDuJoErI < saDuJoErN; saDuJoErI += saDuJoErPorParte) {
                    saDuJoErTramos.add(saDuJoErLocal.subList(saDuJoErI, Math.min(saDuJoErN, saDuJoErI + saDuJoErPorParte)));
                }
            }
            for (int saDuJoErT = 0; saDuJoErT < saDuJoErTramos.size(); saDuJoErT++) {
                if (saDuJoErT > 0) {
                    saDuJoErPuerto++;
                    saDuJoErCarga = 0;
                }
                for (SaDuJoErGabinete saDuJoErG : saDuJoErTramos.get(saDuJoErT)) {
                    int saDuJoErCol = saDuJoErPz.getColumna() + saDuJoErG.columna();
                    int saDuJoErFila = saDuJoErPz.getFila() + saDuJoErG.fila();
                    saDuJoErCarga++;
                    saDuJoErRecorrido.add(new SaDuJoErGabinete(saDuJoErCol, saDuJoErFila, saDuJoErPuerto, saDuJoErCarga, saDuJoErCol * saDuJoErPxX, saDuJoErFila * saDuJoErPxY, saDuJoErPxX, saDuJoErPxY, saDuJoErPz.getNombre()));
                }
            }
        }
        return saDuJoErRecorrido;
    }
}
