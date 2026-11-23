package com.ejemplo.pantallasled.tarjeta;

import java.util.List;

/**
 * Lo que la app leyo de la tarjeta (paso E1, solo lectura).
 *
 * @param puertoSerie   puerto USB/COM usado (por ejemplo COM3)
 * @param modelo        codigo de modelo de la emisora
 * @param nombre        nombre comercial (MCTRL300...) o el del catalogo de modelos
 * @param puertos       puertos de red que tiene la emisora
 * @param paqueteMaximo bytes por peticion que acepta la emisora
 * @param senal         true/false si informa entrada DVI/HDMI; null si no se pudo leer
 * @param brillo        brillo de la primera receptora en %, o -1 si no hay receptoras
 * @param detalle       un registro por puerto de red
 */
public record InfoTarjeta(String puertoSerie, int modelo, String nombre, int puertos, int paqueteMaximo,
                          Boolean senal, double brillo, List<PuertoDetectado> detalle) {

    /** Lo que hay en un puerto de red: su area de captura y las receptoras que respondieron. */
    public record PuertoDetectado(int puerto, int ancho, int alto, int x, int y, List<ReceptoraDetectada> receptoras) {

        /** Numero de puerto como lo ve el usuario (empieza en 1). */
        public int numero() {
            return puerto + 1;
        }
    }

    /**
     * Una receptora que respondio.
     *
     * @param indice orden en el cable (0 = la primera)
     * @param x      posicion X guardada en la emisora (relativa al origen del puerto)
     * @param y      posicion Y guardada en la emisora
     */
    public record ReceptoraDetectada(int indice, int modelo, int ancho, int alto, int x, int y) {
    }

    public int totalReceptoras() {
        return detalle.stream().mapToInt(p -> p.receptoras().size()).sum();
    }

    /** Receptoras que respondieron en cada puerto (indice 0 = puerto 1). */
    public int[] receptorasPorPuerto() {
        int[] r = new int[puertos];
        detalle.forEach(p -> r[p.puerto()] = p.receptoras().size());
        return r;
    }

    public String resumen() {
        StringBuilder sb = new StringBuilder(nombre + " en " + puertoSerie + ": " + puertos + " puertos, "
                + totalReceptoras() + (totalReceptoras() == 1 ? " receptora" : " receptoras"));
        for (PuertoDetectado p : detalle) {
            if (!p.receptoras().isEmpty()) {
                ReceptoraDetectada r = p.receptoras().get(0);
                sb.append("\n  Puerto ").append(p.numero()).append(": ").append(p.receptoras().size())
                        .append(" × ").append(r.ancho()).append("×").append(r.alto()).append(" px");
            }
        }
        return sb.toString();
    }
}
