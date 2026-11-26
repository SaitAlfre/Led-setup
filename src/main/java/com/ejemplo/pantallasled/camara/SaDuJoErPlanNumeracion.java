package com.ejemplo.pantallasled.camara;

import com.ejemplo.pantallasled.tarjeta.SaDuJoErInfoTarjeta;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErInfoTarjeta.SaDuJoErPuertoDetectado;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErInfoTarjeta.SaDuJoErReceptoraDetectada;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErPlanSeteo;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Paso "Numerar": un mapa TEMPORAL (solo RAM, con respaldo) en el que cada receptora muestra un pedazo
 * distinto del video. En ese pedazo la app dibuja «P:01 #009» y una marca ArUco unica, asi la camara puede
 * saber que receptora es cada gabinete, aunque todavia no sepamos donde esta.
 * <p>
 * Reparto: cada puerto empieza en una fila nueva del video y sus receptoras van en filas de izquierda a
 * derecha. Para cada puerto se elige cuantas columnas usar de modo que el rectangulo enviado sea el menor
 * posible, asi nunca pasa el limite de pixeles por puerto si el puerto real ya lo cumple.
 */
public final class SaDuJoErPlanNumeracion {

    /** El diccionario ArUco 4x4 tiene 250 marcas distintas. */
    public static final int MAX_RECEPTORAS = 250;

    /**
     * @param casillas donde muestra cada receptora su numero (en el orden puerto/cable)
     * @param plan     lo que se escribe en la tarjeta para numerar
     * @param errores  si no esta vacio, no se puede numerar
     */
    public record SaDuJoErNumeracion(List<SaDuJoErCasilla> casillas, SaDuJoErPlanSeteo plan, List<String> errores) {

        public boolean saDuJoErSePuede() {
            return errores.isEmpty() && plan.saDuJoErSePuedeSetear();
        }

        public Map<Integer, SaDuJoErCasilla> saDuJoErPorMarca() {
            Map<Integer, SaDuJoErCasilla> saDuJoErM = new HashMap<>();
            casillas.forEach(saDuJoErC -> saDuJoErM.put(saDuJoErC.idMarca(), saDuJoErC));
            return saDuJoErM;
        }
    }

    private SaDuJoErPlanNumeracion() {
    }

    public static SaDuJoErNumeracion saDuJoErCrear(SaDuJoErInfoTarjeta saDuJoErInfo, int saDuJoErAnchoVideo, int saDuJoErAltoVideo) {
        List<String> saDuJoErErrores = new ArrayList<>();
        List<SaDuJoErCasilla> saDuJoErCasillas = new ArrayList<>();
        Map<String, int[]> saDuJoErPosiciones = new HashMap<>();
        if (saDuJoErInfo == null || saDuJoErInfo.saDuJoErTotalReceptoras() == 0) {
            saDuJoErErrores.add("Primero busca la tarjeta: no respondió ninguna receptora.");
            return new SaDuJoErNumeracion(List.of(), new SaDuJoErPlanSeteo(List.of(), List.copyOf(saDuJoErErrores), List.of(), false), saDuJoErErrores);
        }
        if (saDuJoErInfo.saDuJoErTotalReceptoras() > MAX_RECEPTORAS) {
            saDuJoErErrores.add("Hay " + saDuJoErInfo.saDuJoErTotalReceptoras() + " receptoras; la numeración por cámara admite hasta "
                    + MAX_RECEPTORAS + ".");
        }
        int saDuJoErFila = 0;          // en pixeles, donde empieza el siguiente puerto
        int saDuJoErId = 0;
        for (SaDuJoErPuertoDetectado saDuJoErD : saDuJoErInfo.detalle()) {
            List<SaDuJoErReceptoraDetectada> saDuJoErRs = saDuJoErD.receptoras();
            if (saDuJoErRs.isEmpty()) {
                continue;
            }
            int saDuJoErCw = saDuJoErRs.stream().mapToInt(SaDuJoErReceptoraDetectada::ancho).max().orElse(1);
            int saDuJoErCh = saDuJoErRs.stream().mapToInt(SaDuJoErReceptoraDetectada::alto).max().orElse(1);
            int saDuJoErMaxCols = Math.max(1, saDuJoErAnchoVideo / Math.max(1, saDuJoErCw));
            int saDuJoErCols = saDuJoErMejoresColumnas(saDuJoErRs.size(), saDuJoErMaxCols, saDuJoErCw, saDuJoErCh);
            int saDuJoErFilas = (saDuJoErRs.size() + saDuJoErCols - 1) / saDuJoErCols;
            if (saDuJoErFila + saDuJoErFilas * saDuJoErCh > saDuJoErAltoVideo || saDuJoErCw > saDuJoErAnchoVideo) {
                saDuJoErErrores.add("No caben todos los gabinetes en el monitor de " + saDuJoErAnchoVideo + "×" + saDuJoErAltoVideo
                        + " que va a la emisora. Usa una salida de video de mayor resolución.");
                break;
            }
            for (SaDuJoErReceptoraDetectada saDuJoErR : saDuJoErRs) {
                int saDuJoErK = saDuJoErR.indice();
                int saDuJoErX = (saDuJoErK % saDuJoErCols) * saDuJoErCw;
                int saDuJoErY = saDuJoErFila + (saDuJoErK / saDuJoErCols) * saDuJoErCh;
                saDuJoErCasillas.add(new SaDuJoErCasilla(saDuJoErD.puerto(), saDuJoErK, saDuJoErId++, saDuJoErX, saDuJoErY, saDuJoErR.ancho(), saDuJoErR.alto()));
                saDuJoErPosiciones.put(SaDuJoErMapaDesdeCeldas.saDuJoErClave(saDuJoErD.puerto(), saDuJoErK), new int[]{saDuJoErX, saDuJoErY});
            }
            saDuJoErFila += saDuJoErFilas * saDuJoErCh;
        }
        SaDuJoErPlanSeteo saDuJoErPlan = saDuJoErErrores.isEmpty()
                ? SaDuJoErMapaDesdeCeldas.saDuJoErPlan(saDuJoErInfo, saDuJoErPosiciones, "Numeración")
                : new SaDuJoErPlanSeteo(List.of(), List.copyOf(saDuJoErErrores), List.of(), false);
        return new SaDuJoErNumeracion(List.copyOf(saDuJoErCasillas), saDuJoErPlan, List.copyOf(saDuJoErErrores));
    }

    /** Columnas que dan el rectangulo mas chico (a igualdad, el mas ancho: menos filas). */
    static int saDuJoErMejoresColumnas(int saDuJoErN, int saDuJoErMaxCols, int saDuJoErCw, int saDuJoErCh) {
        int saDuJoErMejor = Math.min(saDuJoErN, saDuJoErMaxCols);
        long saDuJoErMejorArea = Long.MAX_VALUE;
        for (int saDuJoErC = Math.min(saDuJoErN, saDuJoErMaxCols); saDuJoErC >= 1; saDuJoErC--) {
            long saDuJoErFilas = (saDuJoErN + saDuJoErC - 1) / saDuJoErC;
            long saDuJoErArea = (long) saDuJoErC * saDuJoErCw * saDuJoErFilas * saDuJoErCh;
            if (saDuJoErArea < saDuJoErMejorArea) {
                saDuJoErMejorArea = saDuJoErArea;
                saDuJoErMejor = saDuJoErC;
            }
        }
        return saDuJoErMejor;
    }
}
