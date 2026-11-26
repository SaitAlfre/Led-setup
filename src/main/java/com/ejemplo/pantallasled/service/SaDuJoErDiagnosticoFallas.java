package com.ejemplo.pantallasled.service;

import com.ejemplo.pantallasled.model.SaDuJoErAlerta;
import com.ejemplo.pantallasled.model.SaDuJoErEstadoGabinete;
import com.ejemplo.pantallasled.model.SaDuJoErGabinete;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Dice donde esta la falla a partir de lo que el tecnico marco en el mapa.
 *
 * <p>La logica se basa en como viaja la senal: la emisora manda los datos por el cable de red
 * al gabinete 1 de cada puerto, y cada receptora los reenvia al siguiente. Por eso:
 * <ul>
 *   <li>Si desde un gabinete en adelante todo esta apagado, la senal se corta ahi: es el cable de red
 *       que llega a ese gabinete o su receptora.</li>
 *   <li>Si un gabinete esta apagado pero los siguientes encienden, la senal si paso por el:
 *       el problema es de energia (fuente, cable de corriente) o de sus modulos.</li>
 *   <li>Si se ven colores raros o franjas, la receptora tiene mal la configuracion del modulo.</li>
 * </ul>
 */
@Service
public class SaDuJoErDiagnosticoFallas {

    public List<SaDuJoErAlerta> saDuJoErDiagnosticar(List<SaDuJoErGabinete> saDuJoErRecorrido, Function<SaDuJoErGabinete, SaDuJoErEstadoGabinete> saDuJoErEstado) {
        List<SaDuJoErAlerta> saDuJoErR = new ArrayList<>();
        if (saDuJoErRecorrido.isEmpty()) {
            return saDuJoErR;
        }
        long saDuJoErApagados = saDuJoErRecorrido.stream().filter(saDuJoErG -> saDuJoErEstado.apply(saDuJoErG) == SaDuJoErEstadoGabinete.APAGADO).count();
        long saDuJoErRaros = saDuJoErRecorrido.stream().filter(saDuJoErG -> saDuJoErEstado.apply(saDuJoErG) == SaDuJoErEstadoGabinete.COLORES_RAROS).count();

        if (saDuJoErApagados == 0 && saDuJoErRaros == 0) {
            saDuJoErR.add(SaDuJoErAlerta.saDuJoErOk("No marcaste fallas. Si toda la pantalla muestra bien el patrón de numeros, "
                    + "la red, la energía y la conexión de pantalla están correctas."));
            return saDuJoErR;
        }
        if (saDuJoErApagados == saDuJoErRecorrido.size()) {
            saDuJoErR.add(SaDuJoErAlerta.saDuJoErError("No enciende ningún gabinete. Revisa en este orden: 1) que la emisora esté encendida, "
                    + "2) el cable HDMI/DVI de la PC a la emisora, 3) que NovaLCT detecte la tarjeta, "
                    + "4) que el brillo no esté en 0 %, 5) que la pantalla tenga energía (breaker)."));
            return saDuJoErR;
        }

        int saDuJoErPuertos = saDuJoErRecorrido.stream().mapToInt(SaDuJoErGabinete::puerto).max().orElse(0);
        for (int saDuJoErP = 1; saDuJoErP <= saDuJoErPuertos; saDuJoErP++) {
            final int saDuJoErPuerto = saDuJoErP;
            List<SaDuJoErGabinete> saDuJoErCable = saDuJoErRecorrido.stream().filter(saDuJoErG -> saDuJoErG.puerto() == saDuJoErPuerto).toList();
            saDuJoErAnalizarPuerto(saDuJoErCable, saDuJoErEstado, saDuJoErR);
        }

        if (saDuJoErRaros > 0) {
            if (saDuJoErRaros + saDuJoErApagados >= saDuJoErRecorrido.size() * 0.8) {
                saDuJoErR.add(SaDuJoErAlerta.saDuJoErError("Casi toda la pantalla tiene colores raros: la configuración de la receptora no "
                        + "coincide con el módulo (chip, escaneo o archivo .rcfgx). Vuelve a cargar el archivo del módulo "
                        + "en NovaLCT y pulsa Enviar y Guardar."));
            } else {
                for (SaDuJoErGabinete saDuJoErG : saDuJoErRecorrido) {
                    if (saDuJoErEstado.apply(saDuJoErG) == SaDuJoErEstadoGabinete.COLORES_RAROS) {
                        saDuJoErR.add(SaDuJoErAlerta.saDuJoErAviso(saDuJoErG.saDuJoErEtiqueta() + " (" + saDuJoErG.saDuJoErUbicacion()
                                + ") con colores raros: esa receptora tiene otra configuración o un módulo/cable plano "
                                + "está dañado. Envía de nuevo la configuración de receptora solo a ese gabinete."));
                    }
                }
            }
        }
        return saDuJoErR;
    }

    private void saDuJoErAnalizarPuerto(List<SaDuJoErGabinete> saDuJoErCable, Function<SaDuJoErGabinete, SaDuJoErEstadoGabinete> saDuJoErEstado, List<SaDuJoErAlerta> saDuJoErR) {
        int saDuJoErN = saDuJoErCable.size();
        boolean[] saDuJoErApagado = new boolean[saDuJoErN];
        for (int saDuJoErI = 0; saDuJoErI < saDuJoErN; saDuJoErI++) {
            saDuJoErApagado[saDuJoErI] = saDuJoErEstado.apply(saDuJoErCable.get(saDuJoErI)) == SaDuJoErEstadoGabinete.APAGADO;
        }
        int saDuJoErPuerto = saDuJoErCable.get(0).puerto();

        // Desde que gabinete en adelante TODO esta apagado (corte de senal)
        int saDuJoErCorte = saDuJoErN;
        while (saDuJoErCorte > 0 && saDuJoErApagado[saDuJoErCorte - 1]) {
            saDuJoErCorte--;
        }
        if (saDuJoErCorte == 0) {
            SaDuJoErGabinete saDuJoErPrimero = saDuJoErCable.get(0);
            saDuJoErR.add(SaDuJoErAlerta.saDuJoErError("Puerto " + saDuJoErPuerto + " sin señal: no enciende ninguno de sus " + saDuJoErN + " gabinetes. "
                    + "Revisa el cable de red que sale del puerto " + saDuJoErPuerto + " de la emisora hasta " + saDuJoErPrimero.saDuJoErEtiqueta()
                    + " (" + saDuJoErPrimero.saDuJoErUbicacion() + ") y la receptora de ese gabinete."));
        } else if (saDuJoErCorte < saDuJoErN) {
            SaDuJoErGabinete saDuJoErUltimoBien = saDuJoErCable.get(saDuJoErCorte - 1);
            SaDuJoErGabinete saDuJoErPrimeroMal = saDuJoErCable.get(saDuJoErCorte);
            saDuJoErR.add(SaDuJoErAlerta.saDuJoErError("Falla de RED en el puerto " + saDuJoErPuerto + ": la señal llega hasta " + saDuJoErUltimoBien.saDuJoErEtiqueta()
                    + " y se corta en " + saDuJoErPrimeroMal.saDuJoErEtiqueta() + " (" + saDuJoErPrimeroMal.saDuJoErUbicacion() + "). Cambia el cable de red entre " + saDuJoErUltimoBien.saDuJoErEtiqueta() + " y "
                    + saDuJoErPrimeroMal.saDuJoErEtiqueta() + "; si sigue igual, es la receptora de " + saDuJoErPrimeroMal.saDuJoErEtiqueta() + "."));
        }

        // Apagados sueltos: la senal paso porque los siguientes encienden
        for (int saDuJoErI = 0; saDuJoErI < saDuJoErCorte; saDuJoErI++) {
            if (saDuJoErApagado[saDuJoErI]) {
                SaDuJoErGabinete saDuJoErG = saDuJoErCable.get(saDuJoErI);
                saDuJoErR.add(SaDuJoErAlerta.saDuJoErAviso("Falla de ENERGÍA en " + saDuJoErG.saDuJoErEtiqueta() + " (" + saDuJoErG.saDuJoErUbicacion() + "): está apagado pero los gabinetes que siguen sí encienden, así que la red "
                        + "funciona. Revisa la fuente de 5 V, el cable de corriente y el fusible o breaker de ese gabinete."));
            }
        }
    }

    /** Atajo para pruebas y para la vista: estados guardados por posicion "col,fila". */
    public static Function<SaDuJoErGabinete, SaDuJoErEstadoGabinete> saDuJoErDesdeMapa(Map<String, SaDuJoErEstadoGabinete> saDuJoErMarcas) {
        return saDuJoErG -> saDuJoErMarcas.getOrDefault(saDuJoErClave(saDuJoErG), SaDuJoErEstadoGabinete.BIEN);
    }

    public static String saDuJoErClave(SaDuJoErGabinete saDuJoErG) {
        return saDuJoErG.columna() + "," + saDuJoErG.fila();
    }
}
