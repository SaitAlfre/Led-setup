package com.ejemplo.pantallasled.camara;

import com.ejemplo.pantallasled.service.SaDuJoErTarjetaNovastarService;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErInfoTarjeta;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErInfoTarjeta.SaDuJoErPuertoDetectado;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErInfoTarjeta.SaDuJoErReceptoraDetectada;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErPlanSeteo;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErPlanSeteo.SaDuJoErPlanPuerto;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErPlanSeteo.SaDuJoErPlanReceptora;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Convierte "donde va cada receptora" (posicion absoluta en el video) en el
 * {@link PlanSeteo} que escribe
 * Setear: area de cada puerto = rectangulo que encierra a sus receptoras, y X/Y
 * de cada receptora relativo al
 * inicio de su puerto, en el orden del cable que dio la tarjeta. Mantiene las
 * mismas guardas que el resto de
 * la app (limite de pixeles por puerto de la MCTRL300).
 */
public final class SaDuJoErMapaDesdeCeldas {

    private SaDuJoErMapaDesdeCeldas() {
    }

    /** Clave de una receptora: "puerto:indice" (ambos desde 0). */
    public static String saDuJoErClave(int saDuJoErPuerto, int saDuJoErIndice) {
        return saDuJoErPuerto + ":" + saDuJoErIndice;
    }

    /**
     * @param posiciones clave → {x, y} absolutos en el video (esquina superior
     *                   izquierda del gabinete)
     * @param titulo     texto corto para las etiquetas de la vista previa
     */
    public static SaDuJoErPlanSeteo saDuJoErPlan(SaDuJoErInfoTarjeta saDuJoErInfo,
            Map<String, int[]> saDuJoErPosiciones, String saDuJoErTitulo) {
        List<String> saDuJoErErrores = new ArrayList<>();
        List<String> saDuJoErAvisos = new ArrayList<>();
        List<SaDuJoErPlanPuerto> saDuJoErPuertos = new ArrayList<>();
        for (int saDuJoErP = 0; saDuJoErP < saDuJoErInfo.puertos(); saDuJoErP++) {
            SaDuJoErPuertoDetectado saDuJoErD = saDuJoErP < saDuJoErInfo.detalle().size()
                    ? saDuJoErInfo.detalle().get(saDuJoErP)
                    : null;
            if (saDuJoErD == null || saDuJoErD.receptoras().isEmpty()) {
                saDuJoErPuertos.add(new SaDuJoErPlanPuerto(saDuJoErP, 0, 0, 0, 0, List.of()));
                continue;
            }
            int saDuJoErOx = Integer.MAX_VALUE;
            int saDuJoErOy = Integer.MAX_VALUE;
            int saDuJoErFx = 0;
            int saDuJoErFy = 0;
            boolean saDuJoErCompleto = true;
            for (SaDuJoErReceptoraDetectada saDuJoErR : saDuJoErD.receptoras()) {
                int[] saDuJoErXy = saDuJoErPosiciones.get(saDuJoErClave(saDuJoErP, saDuJoErR.indice()));
                if (saDuJoErXy == null) {
                    saDuJoErCompleto = false;
                    saDuJoErErrores.add(String.format("Falta ubicar la receptora P:%02d #%03d.", saDuJoErP + 1,
                            saDuJoErR.indice() + 1));
                    continue;
                }
                saDuJoErOx = Math.min(saDuJoErOx, saDuJoErXy[0]);
                saDuJoErOy = Math.min(saDuJoErOy, saDuJoErXy[1]);
                saDuJoErFx = Math.max(saDuJoErFx, saDuJoErXy[0] + saDuJoErR.ancho());
                saDuJoErFy = Math.max(saDuJoErFy, saDuJoErXy[1] + saDuJoErR.alto());
            }
            if (!saDuJoErCompleto) {
                saDuJoErPuertos.add(new SaDuJoErPlanPuerto(saDuJoErP, 0, 0, 0, 0, List.of()));
                continue;
            }
            List<SaDuJoErPlanReceptora> saDuJoErRs = new ArrayList<>();
            for (SaDuJoErReceptoraDetectada saDuJoErR : saDuJoErD.receptoras()) {
                int[] saDuJoErXy = saDuJoErPosiciones.get(saDuJoErClave(saDuJoErP, saDuJoErR.indice()));
                saDuJoErRs.add(new SaDuJoErPlanReceptora(saDuJoErR.indice(), saDuJoErXy[0] - saDuJoErOx,
                        saDuJoErXy[1] - saDuJoErOy, saDuJoErR.ancho(), saDuJoErR.alto(),
                        String.format("%s P:%02d #%03d", saDuJoErTitulo, saDuJoErP + 1, saDuJoErR.indice() + 1)));
            }
            if (saDuJoErFx > 0xFFFF || saDuJoErFy > 0xFFFF) {
                saDuJoErErrores.add("Puerto " + (saDuJoErP + 1) + ": la pantalla es demasiado grande para la emisora.");
            }
            saDuJoErPuertos.add(new SaDuJoErPlanPuerto(saDuJoErP, saDuJoErFx - saDuJoErOx, saDuJoErFy - saDuJoErOy,
                    saDuJoErOx, saDuJoErOy, List.copyOf(saDuJoErRs)));
        }
        saDuJoErErrores.addAll(
                SaDuJoErTarjetaNovastarService.saDuJoErErroresCapacidad(saDuJoErPuertos, saDuJoErInfo.modelo()));
        boolean saDuJoErProbado = SaDuJoErTarjetaNovastarService.saDuJoErEsCasoProbado(saDuJoErPuertos, saDuJoErInfo);
        if (!saDuJoErProbado) {
            saDuJoErAvisos
                    .add("Configuración NO probada en hardware con varias receptoras: la app la escribe en RAM, la"
                            + " comprueba releyendo y no la guarda hasta que mires la pantalla y lo pidas.");
        }
        return new SaDuJoErPlanSeteo(List.copyOf(saDuJoErPuertos), List.copyOf(saDuJoErErrores),
                List.copyOf(saDuJoErAvisos), saDuJoErProbado);
    }
}
