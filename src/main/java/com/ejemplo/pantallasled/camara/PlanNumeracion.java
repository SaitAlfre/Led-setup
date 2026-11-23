package com.ejemplo.pantallasled.camara;

import com.ejemplo.pantallasled.tarjeta.InfoTarjeta;
import com.ejemplo.pantallasled.tarjeta.InfoTarjeta.PuertoDetectado;
import com.ejemplo.pantallasled.tarjeta.InfoTarjeta.ReceptoraDetectada;
import com.ejemplo.pantallasled.tarjeta.PlanSeteo;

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
public final class PlanNumeracion {

    /** El diccionario ArUco 4x4 tiene 250 marcas distintas. */
    public static final int MAX_RECEPTORAS = 250;

    /**
     * @param casillas donde muestra cada receptora su numero (en el orden puerto/cable)
     * @param plan     lo que se escribe en la tarjeta para numerar
     * @param errores  si no esta vacio, no se puede numerar
     */
    public record Numeracion(List<Casilla> casillas, PlanSeteo plan, List<String> errores) {

        public boolean sePuede() {
            return errores.isEmpty() && plan.sePuedeSetear();
        }

        public Map<Integer, Casilla> porMarca() {
            Map<Integer, Casilla> m = new HashMap<>();
            casillas.forEach(c -> m.put(c.idMarca(), c));
            return m;
        }
    }

    private PlanNumeracion() {
    }

    public static Numeracion crear(InfoTarjeta info, int anchoVideo, int altoVideo) {
        List<String> errores = new ArrayList<>();
        List<Casilla> casillas = new ArrayList<>();
        Map<String, int[]> posiciones = new HashMap<>();
        if (info == null || info.totalReceptoras() == 0) {
            errores.add("Primero busca la tarjeta: no respondió ninguna receptora.");
            return new Numeracion(List.of(), new PlanSeteo(List.of(), List.copyOf(errores), List.of(), false), errores);
        }
        if (info.totalReceptoras() > MAX_RECEPTORAS) {
            errores.add("Hay " + info.totalReceptoras() + " receptoras; la numeración por cámara admite hasta "
                    + MAX_RECEPTORAS + ".");
        }
        int fila = 0;          // en pixeles, donde empieza el siguiente puerto
        int id = 0;
        for (PuertoDetectado d : info.detalle()) {
            List<ReceptoraDetectada> rs = d.receptoras();
            if (rs.isEmpty()) {
                continue;
            }
            int cw = rs.stream().mapToInt(ReceptoraDetectada::ancho).max().orElse(1);
            int ch = rs.stream().mapToInt(ReceptoraDetectada::alto).max().orElse(1);
            int maxCols = Math.max(1, anchoVideo / Math.max(1, cw));
            int cols = mejoresColumnas(rs.size(), maxCols, cw, ch);
            int filas = (rs.size() + cols - 1) / cols;
            if (fila + filas * ch > altoVideo || cw > anchoVideo) {
                errores.add("No caben todos los gabinetes en el monitor de " + anchoVideo + "×" + altoVideo
                        + " que va a la emisora. Usa una salida de video de mayor resolución.");
                break;
            }
            for (ReceptoraDetectada r : rs) {
                int k = r.indice();
                int x = (k % cols) * cw;
                int y = fila + (k / cols) * ch;
                casillas.add(new Casilla(d.puerto(), k, id++, x, y, r.ancho(), r.alto()));
                posiciones.put(MapaDesdeCeldas.clave(d.puerto(), k), new int[]{x, y});
            }
            fila += filas * ch;
        }
        PlanSeteo plan = errores.isEmpty()
                ? MapaDesdeCeldas.plan(info, posiciones, "Numeración")
                : new PlanSeteo(List.of(), List.copyOf(errores), List.of(), false);
        return new Numeracion(List.copyOf(casillas), plan, List.copyOf(errores));
    }

    /** Columnas que dan el rectangulo mas chico (a igualdad, el mas ancho: menos filas). */
    static int mejoresColumnas(int n, int maxCols, int cw, int ch) {
        int mejor = Math.min(n, maxCols);
        long mejorArea = Long.MAX_VALUE;
        for (int c = Math.min(n, maxCols); c >= 1; c--) {
            long filas = (n + c - 1) / c;
            long area = (long) c * cw * filas * ch;
            if (area < mejorArea) {
                mejorArea = area;
                mejor = c;
            }
        }
        return mejor;
    }
}
