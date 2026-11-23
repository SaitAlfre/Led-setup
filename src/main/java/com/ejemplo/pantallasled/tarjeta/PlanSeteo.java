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
public record PlanSeteo(List<PlanPuerto> puertos, List<String> errores, List<String> avisos, boolean probado) {

    /**
     * Lo que se escribe para un puerto.
     *
     * @param puerto      0 = puerto 1
     * @param ancho       ancho del area del puerto (0 = puerto sin uso)
     * @param x           origen X del puerto dentro del video
     * @param receptoras  en el orden del cable
     */
    public record PlanPuerto(int puerto, int ancho, int alto, int x, int y, List<PlanReceptora> receptoras) {
        public int numero() {
            return puerto + 1;
        }
    }

    /**
     * Una receptora en el orden del cable. X/Y son relativos al origen del puerto (asi los guarda la emisora).
     */
    public record PlanReceptora(int indice, int x, int y, int ancho, int alto, String etiqueta) {
    }

    public boolean sePuedeSetear() {
        return errores.isEmpty();
    }

    public int totalReceptoras() {
        return puertos.stream().mapToInt(p -> p.receptoras().size()).sum();
    }

    /** Una linea con lo que se va a escribir, para el usuario. */
    public String resumen() {
        long usados = puertos.stream().filter(p -> !p.receptoras().isEmpty()).count();
        return totalReceptoras() + (totalReceptoras() == 1 ? " receptora" : " receptoras") + " en " + usados
                + (usados == 1 ? " puerto" : " puertos") + ": se escribe el área de los " + puertos.size()
                + " puertos y la posición X/Y de cada receptora (X/Y relativos al inicio de su puerto).";
    }

    /** Texto para la vista previa y el dialogo de confirmacion. */
    public String describir() {
        StringBuilder sb = new StringBuilder();
        for (PlanPuerto p : puertos) {
            if (p.receptoras().isEmpty() && p.ancho() == 0 && p.alto() == 0) {
                sb.append("Puerto ").append(p.numero()).append(": sin uso (área 0×0)\n");
                continue;
            }
            sb.append("Puerto ").append(p.numero()).append(": área ").append(p.ancho()).append("×").append(p.alto())
                    .append(" en X ").append(p.x()).append(", Y ").append(p.y()).append('\n');
            for (PlanReceptora r : p.receptoras()) {
                sb.append("   ").append(r.indice() + 1).append(". ").append(r.etiqueta()).append(" → X ").append(r.x())
                        .append(", Y ").append(r.y()).append(", carga ").append(r.ancho())
                        .append("×").append(r.alto()).append('\n');
            }
        }
        return sb.toString().stripTrailing();
    }
}
