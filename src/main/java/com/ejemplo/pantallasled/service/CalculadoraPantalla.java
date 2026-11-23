package com.ejemplo.pantallasled.service;

import com.ejemplo.pantallasled.model.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Hace todos los calculos de una pantalla. No toca la base de datos ni la red,
 * por eso responde en microsegundos y funciona sin internet.
 */
@Service
@RequiredArgsConstructor
public class CalculadoraPantalla {

    /** Uso maximo recomendado de una fuente (no cargarla al 100 %). */
    static final double USO_FUENTE = 0.8;
    /** Un circuito de 16 A trabajando al 80 %. */
    static final double AMPERIOS_CIRCUITO = 16 * 0.8;
    /** Diferencia de medida que se acepta sin avisar (5 cm). */
    static final double TOLERANCIA_M = 0.05;

    private final ParametrosTecnicos parametros;
    private final GuiaNovaLct guia;

    public ResultadoPantalla calcular(Proyecto p) {
        Modulo m = p.getModulo();
        TarjetaEmisora emisora = p.getEmisora();
        TarjetaReceptora receptora = p.getReceptora();
        int gx = Math.max(1, p.getModulosAncho());
        int gy = Math.max(1, p.getModulosAlto());

        int cabMmX = m.getAnchoMm() * gx;
        int cabMmY = m.getAltoMm() * gy;
        int pxX = m.getPixelesX() * gx;
        int pxY = m.getPixelesY() * gy;
        long pxGabinete = (long) pxX * pxY;
        int maxPorPuerto = (int) Math.max(1, parametros.capacidadPuerto() / pxGabinete);

        int columnas;
        int filas;
        List<Gabinete> recorrido;
        if (p.porPiezas()) {
            // Pantalla por piezas: la cuadricula es el rectangulo que envuelve a todas las piezas
            columnas = Math.max(1, p.getPiezas().stream().mapToInt(z -> z.getColumna() + z.getAncho()).max().orElse(1));
            filas = Math.max(1, p.getPiezas().stream().mapToInt(z -> z.getFila() + z.getAlto()).max().orElse(1));
            recorrido = RecorridoPiezas.calcular(p.getPiezas(), pxX, pxY, maxPorPuerto);
        } else {
            columnas = Math.max(1, (int) Math.round(p.getAnchoDeseadoM() * 1000 / cabMmX));
            filas = Math.max(1, (int) Math.round(p.getAltoDeseadoM() * 1000 / cabMmY));
            recorrido = RecorridoCableado.calcular(columnas, filas, pxX, pxY,
                    p.getSentido(), p.getEsquina(), maxPorPuerto);
        }

        int resX = columnas * pxX;
        int resY = filas * pxY;
        int gabinetes = recorrido.size();
        long totalPx = gabinetes * pxGabinete;
        int modulos = gabinetes * gx * gy;
        double anchoReal = columnas * cabMmX / 1000.0;
        double altoReal = filas * cabMmY / 1000.0;
        double area = gabinetes * (cabMmX / 1000.0) * (cabMmY / 1000.0);
        int puertos = recorrido.isEmpty() ? 0 : recorrido.get(recorrido.size() - 1).puerto();
        int[] porPuerto = new int[puertos];
        recorrido.forEach(g -> porPuerto[g.puerto() - 1]++);
        int masCargado = Arrays.stream(porPuerto).max().orElse(0);
        double carga = masCargado * pxGabinete / (double) parametros.capacidadPuerto();

        double consumoMax = modulos * m.getConsumoMaxW();
        double consumoProm = modulos * m.getConsumoPromW();
        int voltaje = p.getVoltaje() > 0 ? p.getVoltaje() : 220;
        double corriente = consumoMax / voltaje;
        int fuentesPorGabinete = (int) Math.ceil(
                gx * gy * m.getConsumoMaxW() / (parametros.potenciaFuenteW() * USO_FUENTE));
        int circuitos = Math.max(1, (int) Math.ceil(corriente / AMPERIOS_CIRCUITO));

        List<Alerta> alertas = revisar(p, columnas, filas, anchoReal, altoReal, cabMmX, cabMmY,
                pxX, pxY, resX, resY, totalPx, puertos, masCargado, carga, emisora, receptora,
                maxPorPuerto, pxGabinete);
        revisarRectangulosPorPuerto(recorrido, alertas);

        ResultadoPantalla resultado = new ResultadoPantalla(columnas, filas, pxX, pxY, cabMmX, cabMmY,
                resX, resY, totalPx, anchoReal, altoReal, area, gabinetes, modulos,
                puertos, emisora.getPuertos(), masCargado, carga, consumoMax, consumoProm, corriente,
                fuentesPorGabinete, fuentesPorGabinete * gabinetes, circuitos,
                modulos * m.getPesoKg(), m.getPitch(), m.getPitch() * 3,
                List.copyOf(recorrido), List.copyOf(alertas), List.of());
        return resultado.conPasos(guia.pasos(p, resultado));
    }

    /**
     * Cada puerto envia el RECTANGULO que envuelve a sus gabinetes, no solo los gabinetes. En una figura con
     * huecos ese rectangulo puede pasar la capacidad aunque los gabinetes entren. En la prueba real del
     * 15/11/2026 un area de 1280x640 (819 200 px) en un puerto de la MCTRL300 dejo la imagen congelada con una
     * franja, aunque la relectura coincidia. Setear directo bloquea ese caso; aqui se avisa antes.
     */
    private void revisarRectangulosPorPuerto(List<Gabinete> recorrido, List<Alerta> a) {
        java.util.Map<Integer, List<Gabinete>> porPuerto = new java.util.TreeMap<>();
        recorrido.forEach(g -> porPuerto.computeIfAbsent(g.puerto(), k -> new ArrayList<>()).add(g));
        porPuerto.forEach((puerto, gs) -> {
            int x0 = gs.stream().mapToInt(Gabinete::x).min().orElse(0);
            int y0 = gs.stream().mapToInt(Gabinete::y).min().orElse(0);
            int x1 = gs.stream().mapToInt(g -> g.x() + g.anchoPx()).max().orElse(0);
            int y1 = gs.stream().mapToInt(g -> g.y() + g.altoPx()).max().orElse(0);
            long px = (long) (x1 - x0) * (y1 - y0);
            if (px > parametros.capacidadPuerto()) {
                a.add(Alerta.aviso(String.format(Locale.ROOT,
                        "Puerto %d: sus gabinetes entran, pero el rectángulo que envía (%dx%d = %,d px) pasa los %,d px"
                                + " de un puerto. Setear directo no lo enviará a la MCTRL300: reparte las piezas en más"
                                + " puertos o configúralo en NovaLCT.",
                        puerto, x1 - x0, y1 - y0, px, parametros.capacidadPuerto())));
            }
        });
    }

    private List<Alerta> revisar(Proyecto p, int columnas, int filas, double anchoReal, double altoReal,
                                 int cabMmX, int cabMmY, int pxX, int pxY, int resX, int resY,
                                 long totalPx, int puertos, int masCargado, double carga,
                                 TarjetaEmisora emisora, TarjetaReceptora receptora,
                                 int maxPorPuerto, long pxGabinete) {
        List<Alerta> a = new ArrayList<>();

        if (pxGabinete > parametros.capacidadPuerto()) {
            a.add(Alerta.error("Un solo gabinete (" + pxX + "x" + pxY + " px) supera lo que carga un puerto. "
                    + "Usa menos módulos por gabinete."));
        }
        if (pxX > receptora.getAnchoMax() || pxY > receptora.getAltoMax()) {
            a.add(Alerta.error("El gabinete mide " + pxX + "x" + pxY + " px y la receptora " + receptora.getNombre()
                    + " llega a " + receptora.getAnchoMax() + "x" + receptora.getAltoMax()
                    + ". Pon menos módulos por gabinete o usa otra receptora."));
        } else {
            a.add(Alerta.ok("La receptora " + receptora.getNombre() + " soporta el gabinete de "
                    + pxX + "x" + pxY + " px."));
        }

        if (puertos > emisora.getPuertos()) {
            a.add(Alerta.error("Necesitas " + puertos + " puertos y la " + emisora.getNombre() + " tiene "
                    + emisora.getPuertos() + ". Elige una emisora con más puertos."));
        } else {
            a.add(Alerta.ok("Usas " + puertos + " de " + emisora.getPuertos() + " puertos. El más cargado lleva "
                    + masCargado + " gabinetes (" + pct(carga) + " de su capacidad)."));
            if (carga > 0.95) {
                a.add(Alerta.aviso("Un puerto está al " + pct(carga) + ". Funciona, pero deja margen si puedes."));
            }
        }

        if (totalPx > emisora.getCapacidadPixeles()) {
            a.add(Alerta.error(String.format(Locale.ROOT, "La pantalla tiene %,d px y la emisora maneja hasta %,d px.",
                    totalPx, emisora.getCapacidadPixeles())));
        }
        if (resX > emisora.getAnchoMax() || resY > emisora.getAltoMax()) {
            a.add(Alerta.error("La resolución " + resX + "x" + resY + " pasa el máximo de la emisora ("
                    + emisora.getAnchoMax() + " de ancho, " + emisora.getAltoMax() + " de alto)."));
        }

        if (p.porPiezas()) {
            revisarPiezas(p, a);
        } else {
            double difAncho = Math.abs(anchoReal - p.getAnchoDeseadoM());
            double difAlto = Math.abs(altoReal - p.getAltoDeseadoM());
            if (difAncho > TOLERANCIA_M || difAlto > TOLERANCIA_M) {
                a.add(Alerta.aviso(String.format(Locale.ROOT,
                        "Pediste %.2f x %.2f m; con gabinetes de %d x %d mm la medida real es %.2f x %.2f m.",
                        p.getAnchoDeseadoM(), p.getAltoDeseadoM(), cabMmX, cabMmY, anchoReal, altoReal)));
            } else {
                a.add(Alerta.ok(String.format(Locale.ROOT, "La medida calza con los gabinetes: %.2f x %.2f m.",
                        anchoReal, altoReal)));
            }
        }

        int maxCols = 1920 / pxX;
        int maxFilas = 1080 / pxY;
        if (resX > 1920 || resY > 1080) {
            a.add(Alerta.aviso("No entra en un procesador de 1920x1080: la pantalla mide " + resX + "x" + resY
                    + " px. Con este gabinete caben como máximo " + maxCols + " columnas x " + maxFilas
                    + " filas (" + (maxCols * pxX) + "x" + (maxFilas * pxY) + " px). Usa un procesador 4K o divide la pantalla."));
        } else {
            a.add(Alerta.ok("Entra en un procesador de 1920x1080 (usa " + resX + "x" + resY + " px, máximo "
                    + maxCols + " x " + maxFilas + " gabinetes). En la PC captura desde X=0, Y=0."));
        }

        if (p.getModulo().getAmbiente() == Ambiente.INTERIOR && p.getModulo().getPitch() >= 8) {
            a.add(Alerta.aviso("Módulo de pitch grande marcado como interior: revisa la distancia de visión."));
        }
        if (!p.porPiezas() && maxPorPuerto < (p.getSentido() == SentidoCableado.VERTICAL ? filas : columnas)) {
            a.add(Alerta.aviso("Una línea completa no entra en un puerto, el zigzag se corta a la mitad. "
                    + "Prueba el otro sentido de cableado."));
        }
        return a;
    }

    /** Piezas encimadas o mal definidas, y resumen de la forma. */
    private void revisarPiezas(Proyecto p, List<Alerta> a) {
        List<Pieza> piezas = p.getPiezas();
        boolean problema = false;
        for (int i = 0; i < piezas.size(); i++) {
            Pieza x = piezas.get(i);
            if (x.getAncho() < 1 || x.getAlto() < 1 || x.getColumna() < 0 || x.getFila() < 0) {
                a.add(Alerta.error("La pieza " + x.getNombre() + " tiene un tamaño o posición no válidos."));
                problema = true;
            }
            for (int j = i + 1; j < piezas.size(); j++) {
                Pieza y = piezas.get(j);
                boolean encima = x.getColumna() < y.getColumna() + y.getAncho() && y.getColumna() < x.getColumna() + x.getAncho()
                        && x.getFila() < y.getFila() + y.getAlto() && y.getFila() < x.getFila() + x.getAlto();
                if (encima) {
                    a.add(Alerta.error("Las piezas " + x.getNombre() + " y " + y.getNombre()
                            + " se enciman: comparten gabinetes. Muévelas en el editor de piezas."));
                    problema = true;
                }
            }
        }
        if (!problema) {
            StringBuilder orden = new StringBuilder();
            for (Pieza x : piezas) {
                orden.append(orden.isEmpty() ? "" : " → ").append(x.getNombre());
            }
            a.add(Alerta.ok("Pantalla por piezas (" + piezas.size() + "): el cable va " + orden + "."));
        }
    }

    static String pct(double v) {
        return Math.round(v * 100) + " %";
    }
}
