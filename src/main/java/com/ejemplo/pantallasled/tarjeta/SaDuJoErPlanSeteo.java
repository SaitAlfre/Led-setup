package com.ejemplo.pantallasled.tarjeta;

import java.util.List;

/**
 * Exactamente lo que "Setear" va a escribir en la tarjeta. Se arma desde el recorrido del proyecto y se
 * muestra al usuario antes de tocar nada.
 *
 * @param puertos  un elemento por cada puerto de la emisora (incluidos los que quedan vacios)
 * @param errores  problemas que impiden setear (por ejemplo, la cantidad de receptoras no coincide)
 * @param avisos   cosas a revisar que no bloquean
 * @param probado  true solo para MCTRL300, una receptora 128×128 en puerto 1 y origen 0,0
 */
public record SaDuJoErPlanSeteo(List<SaDuJoErPlanPuerto> puertos, List<String> errores, List<String> avisos, boolean probado) {

    /**
     * Lo que se escribe para un puerto.
     *
     * @param puerto      0 = puerto 1
     * @param ancho       ancho del area del puerto (0 = puerto sin uso)
     * @param x           origen X del puerto dentro del video
     * @param receptoras  en el orden del cable
     */
    public record SaDuJoErPlanPuerto(int puerto, int ancho, int alto, int x, int y, List<SaDuJoErPlanReceptora> receptoras) {
        public int saDuJoErNumero() {
            return puerto + 1;
        }
    }

    /**
     * Una receptora en el orden del cable. X/Y son relativos al origen del puerto (asi los guarda la emisora).
     */
    public record SaDuJoErPlanReceptora(int indice, int x, int y, int ancho, int alto, String etiqueta) {
    }

    public boolean saDuJoErSePuedeSetear() {
        return errores.isEmpty();
    }

    public int saDuJoErTotalReceptoras() {
        return puertos.stream().mapToInt(saDuJoErP -> saDuJoErP.receptoras().size()).sum();
    }

    /** Una linea con lo que se va a escribir, para el usuario. */
    public String saDuJoErResumen() {
        long saDuJoErUsados = puertos.stream().filter(saDuJoErP -> !saDuJoErP.receptoras().isEmpty()).count();
        return saDuJoErTotalReceptoras() + (saDuJoErTotalReceptoras() == 1 ? " receptora" : " receptoras") + " en " + saDuJoErUsados
                + (saDuJoErUsados == 1 ? " puerto" : " puertos") + ": se escribe el área de los " + puertos.size()
                + " puertos y la posición X/Y de cada receptora (X/Y relativos al inicio de su puerto).";
    }

    /** Texto para la vista previa y el dialogo de confirmacion. */
    public String saDuJoErDescribir() {
        StringBuilder saDuJoErSb = new StringBuilder();
        for (SaDuJoErPlanPuerto saDuJoErP : puertos) {
            if (saDuJoErP.receptoras().isEmpty() && saDuJoErP.ancho() == 0 && saDuJoErP.alto() == 0) {
                saDuJoErSb.append("Puerto ").append(saDuJoErP.saDuJoErNumero()).append(": sin uso (área 0×0)\n");
                continue;
            }
            saDuJoErSb.append("Puerto ").append(saDuJoErP.saDuJoErNumero()).append(": área ").append(saDuJoErP.ancho()).append("×").append(saDuJoErP.alto())
                    .append(" en X ").append(saDuJoErP.x()).append(", Y ").append(saDuJoErP.y()).append('\n');
            for (SaDuJoErPlanReceptora saDuJoErR : saDuJoErP.receptoras()) {
                saDuJoErSb.append("   ").append(saDuJoErR.indice() + 1).append(". ").append(saDuJoErR.etiqueta()).append(" → X ").append(saDuJoErR.x())
                        .append(", Y ").append(saDuJoErR.y()).append(", carga ").append(saDuJoErR.ancho())
                        .append("×").append(saDuJoErR.alto()).append('\n');
            }
        }
        return saDuJoErSb.toString().stripTrailing();
    }
}
