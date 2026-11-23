package com.ejemplo.pantallasled.service;

import com.ejemplo.pantallasled.model.Alerta;
import com.ejemplo.pantallasled.model.EstadoGabinete;
import com.ejemplo.pantallasled.model.Gabinete;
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
public class DiagnosticoFallas {

    public List<Alerta> diagnosticar(List<Gabinete> recorrido, Function<Gabinete, EstadoGabinete> estado) {
        List<Alerta> r = new ArrayList<>();
        if (recorrido.isEmpty()) {
            return r;
        }
        long apagados = recorrido.stream().filter(g -> estado.apply(g) == EstadoGabinete.APAGADO).count();
        long raros = recorrido.stream().filter(g -> estado.apply(g) == EstadoGabinete.COLORES_RAROS).count();

        if (apagados == 0 && raros == 0) {
            r.add(Alerta.ok("No marcaste fallas. Si toda la pantalla muestra bien el patrón de numeros, "
                    + "la red, la energía y la conexión de pantalla están correctas."));
            return r;
        }
        if (apagados == recorrido.size()) {
            r.add(Alerta.error("No enciende ningún gabinete. Revisa en este orden: 1) que la emisora esté encendida, "
                    + "2) el cable HDMI/DVI de la PC a la emisora, 3) que NovaLCT detecte la tarjeta, "
                    + "4) que el brillo no esté en 0 %, 5) que la pantalla tenga energía (breaker)."));
            return r;
        }

        int puertos = recorrido.stream().mapToInt(Gabinete::puerto).max().orElse(0);
        for (int p = 1; p <= puertos; p++) {
            final int puerto = p;
            List<Gabinete> cable = recorrido.stream().filter(g -> g.puerto() == puerto).toList();
            analizarPuerto(cable, estado, r);
        }

        if (raros > 0) {
            if (raros + apagados >= recorrido.size() * 0.8) {
                r.add(Alerta.error("Casi toda la pantalla tiene colores raros: la configuración de la receptora no "
                        + "coincide con el módulo (chip, escaneo o archivo .rcfgx). Vuelve a cargar el archivo del módulo "
                        + "en NovaLCT y pulsa Enviar y Guardar."));
            } else {
                for (Gabinete g : recorrido) {
                    if (estado.apply(g) == EstadoGabinete.COLORES_RAROS) {
                        r.add(Alerta.aviso(g.etiqueta() + " (" + g.ubicacion()
                                + ") con colores raros: esa receptora tiene otra configuración o un módulo/cable plano "
                                + "está dañado. Envía de nuevo la configuración de receptora solo a ese gabinete."));
                    }
                }
            }
        }
        return r;
    }

    private void analizarPuerto(List<Gabinete> cable, Function<Gabinete, EstadoGabinete> estado, List<Alerta> r) {
        int n = cable.size();
        boolean[] apagado = new boolean[n];
        for (int i = 0; i < n; i++) {
            apagado[i] = estado.apply(cable.get(i)) == EstadoGabinete.APAGADO;
        }
        int puerto = cable.get(0).puerto();

        // Desde que gabinete en adelante TODO esta apagado (corte de senal)
        int corte = n;
        while (corte > 0 && apagado[corte - 1]) {
            corte--;
        }
        if (corte == 0) {
            Gabinete primero = cable.get(0);
            r.add(Alerta.error("Puerto " + puerto + " sin señal: no enciende ninguno de sus " + n + " gabinetes. "
                    + "Revisa el cable de red que sale del puerto " + puerto + " de la emisora hasta " + primero.etiqueta()
                    + " (" + primero.ubicacion() + ") y la receptora de ese gabinete."));
        } else if (corte < n) {
            Gabinete ultimoBien = cable.get(corte - 1);
            Gabinete primeroMal = cable.get(corte);
            r.add(Alerta.error("Falla de RED en el puerto " + puerto + ": la señal llega hasta " + ultimoBien.etiqueta()
                    + " y se corta en " + primeroMal.etiqueta() + " (" + primeroMal.ubicacion() + "). Cambia el cable de red entre " + ultimoBien.etiqueta() + " y "
                    + primeroMal.etiqueta() + "; si sigue igual, es la receptora de " + primeroMal.etiqueta() + "."));
        }

        // Apagados sueltos: la senal paso porque los siguientes encienden
        for (int i = 0; i < corte; i++) {
            if (apagado[i]) {
                Gabinete g = cable.get(i);
                r.add(Alerta.aviso("Falla de ENERGÍA en " + g.etiqueta() + " (" + g.ubicacion() + "): está apagado pero los gabinetes que siguen sí encienden, así que la red "
                        + "funciona. Revisa la fuente de 5 V, el cable de corriente y el fusible o breaker de ese gabinete."));
            }
        }
    }

    /** Atajo para pruebas y para la vista: estados guardados por posicion "col,fila". */
    public static Function<Gabinete, EstadoGabinete> desdeMapa(Map<String, EstadoGabinete> marcas) {
        return g -> marcas.getOrDefault(clave(g), EstadoGabinete.BIEN);
    }

    public static String clave(Gabinete g) {
        return g.columna() + "," + g.fila();
    }
}
