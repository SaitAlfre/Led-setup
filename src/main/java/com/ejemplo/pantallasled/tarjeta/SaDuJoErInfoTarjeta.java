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
public record SaDuJoErInfoTarjeta(String puertoSerie, int modelo, String nombre, int puertos, int paqueteMaximo,
                          Boolean senal, double brillo, List<SaDuJoErPuertoDetectado> detalle) {

    /** Lo que hay en un puerto de red: su area de captura y las receptoras que respondieron. */
    public record SaDuJoErPuertoDetectado(int puerto, int ancho, int alto, int x, int y, List<SaDuJoErReceptoraDetectada> receptoras) {

        /** Numero de puerto como lo ve el usuario (empieza en 1). */
        public int saDuJoErNumero() {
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
    public record SaDuJoErReceptoraDetectada(int indice, int modelo, int ancho, int alto, int x, int y) {
    }

    public int saDuJoErTotalReceptoras() {
        return detalle.stream().mapToInt(saDuJoErP -> saDuJoErP.receptoras().size()).sum();
    }

    /** Receptoras que respondieron en cada puerto (indice 0 = puerto 1). */
    public int[] saDuJoErReceptorasPorPuerto() {
        int[] saDuJoErR = new int[puertos];
        detalle.forEach(saDuJoErP -> saDuJoErR[saDuJoErP.puerto()] = saDuJoErP.receptoras().size());
        return saDuJoErR;
    }

    public String saDuJoErResumen() {
        StringBuilder saDuJoErSb = new StringBuilder(nombre + " en " + puertoSerie + ": " + puertos + " puertos, "
                + saDuJoErTotalReceptoras() + (saDuJoErTotalReceptoras() == 1 ? " receptora" : " receptoras"));
        for (SaDuJoErPuertoDetectado saDuJoErP : detalle) {
            if (!saDuJoErP.receptoras().isEmpty()) {
                SaDuJoErReceptoraDetectada saDuJoErR = saDuJoErP.receptoras().get(0);
                saDuJoErSb.append("\n  Puerto ").append(saDuJoErP.saDuJoErNumero()).append(": ").append(saDuJoErP.receptoras().size())
                        .append(" × ").append(saDuJoErR.ancho()).append("×").append(saDuJoErR.alto()).append(" px");
            }
        }
        return saDuJoErSb.toString();
    }
}
