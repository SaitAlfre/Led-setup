package com.ejemplo.pantallasled.camara;

import com.ejemplo.pantallasled.service.TarjetaNovastarService;
import com.ejemplo.pantallasled.tarjeta.InfoTarjeta;
import com.ejemplo.pantallasled.tarjeta.InfoTarjeta.PuertoDetectado;
import com.ejemplo.pantallasled.tarjeta.InfoTarjeta.ReceptoraDetectada;
import com.ejemplo.pantallasled.tarjeta.PlanSeteo;
import com.ejemplo.pantallasled.tarjeta.PlanSeteo.PlanPuerto;
import com.ejemplo.pantallasled.tarjeta.PlanSeteo.PlanReceptora;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Convierte "donde va cada receptora" (posicion absoluta en el video) en el {@link PlanSeteo} que escribe
 * Setear: area de cada puerto = rectangulo que encierra a sus receptoras, y X/Y de cada receptora relativo al
 * inicio de su puerto, en el orden del cable que dio la tarjeta. Mantiene las mismas guardas que el resto de
 * la app (limite de pixeles por puerto de la MCTRL300).
 */
public final class MapaDesdeCeldas {

    private MapaDesdeCeldas() {
    }

    /** Clave de una receptora: "puerto:indice" (ambos desde 0). */
    public static String clave(int puerto, int indice) {
        return puerto + ":" + indice;
    }

    /**
     * @param posiciones clave → {x, y} absolutos en el video (esquina superior izquierda del gabinete)
     * @param titulo     texto corto para las etiquetas de la vista previa
     */
    public static PlanSeteo plan(InfoTarjeta info, Map<String, int[]> posiciones, String titulo) {
        List<String> errores = new ArrayList<>();
        List<String> avisos = new ArrayList<>();
        List<PlanPuerto> puertos = new ArrayList<>();
        for (int p = 0; p < info.puertos(); p++) {
            PuertoDetectado d = p < info.detalle().size() ? info.detalle().get(p) : null;
            if (d == null || d.receptoras().isEmpty()) {
                puertos.add(new PlanPuerto(p, 0, 0, 0, 0, List.of()));
                continue;
            }
            int ox = Integer.MAX_VALUE;
            int oy = Integer.MAX_VALUE;
            int fx = 0;
            int fy = 0;
            boolean completo = true;
            for (ReceptoraDetectada r : d.receptoras()) {
                int[] xy = posiciones.get(clave(p, r.indice()));
                if (xy == null) {
                    completo = false;
                    errores.add(String.format("Falta ubicar la receptora P:%02d #%03d.", p + 1, r.indice() + 1));
                    continue;
                }
                ox = Math.min(ox, xy[0]);
                oy = Math.min(oy, xy[1]);
                fx = Math.max(fx, xy[0] + r.ancho());
                fy = Math.max(fy, xy[1] + r.alto());
            }
            if (!completo) {
                puertos.add(new PlanPuerto(p, 0, 0, 0, 0, List.of()));
                continue;
            }
            List<PlanReceptora> rs = new ArrayList<>();
            for (ReceptoraDetectada r : d.receptoras()) {
                int[] xy = posiciones.get(clave(p, r.indice()));
                rs.add(new PlanReceptora(r.indice(), xy[0] - ox, xy[1] - oy, r.ancho(), r.alto(),
                        String.format("%s P:%02d #%03d", titulo, p + 1, r.indice() + 1)));
            }
            if (fx > 0xFFFF || fy > 0xFFFF) {
                errores.add("Puerto " + (p + 1) + ": la pantalla es demasiado grande para la emisora.");
            }
            puertos.add(new PlanPuerto(p, fx - ox, fy - oy, ox, oy, List.copyOf(rs)));
        }
        errores.addAll(TarjetaNovastarService.erroresCapacidad(puertos, info.modelo()));
        boolean probado = TarjetaNovastarService.esCasoProbado(puertos, info);
        if (!probado) {
            avisos.add("Configuración NO probada en hardware con varias receptoras: la app la escribe en RAM, la"
                    + " comprueba releyendo y no la guarda hasta que mires la pantalla y lo pidas.");
        }
        return new PlanSeteo(List.copyOf(puertos), List.copyOf(errores), List.copyOf(avisos), probado);
    }
}
