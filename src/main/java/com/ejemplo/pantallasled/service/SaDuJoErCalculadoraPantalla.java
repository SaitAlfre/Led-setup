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
public class SaDuJoErCalculadoraPantalla {

    /** Uso maximo recomendado de una fuente (no cargarla al 100 %). */
    static final double USO_FUENTE = 0.8;
    /** Un circuito de 16 A trabajando al 80 %. */
    static final double AMPERIOS_CIRCUITO = 16 * 0.8;
    /** Diferencia de medida que se acepta sin avisar (5 cm). */
    static final double TOLERANCIA_M = 0.05;

    private final SaDuJoErParametrosTecnicos parametros;
    private final SaDuJoErGuiaNovaLct guia;

    public SaDuJoErResultadoPantalla saDuJoErCalcular(SaDuJoErProyecto saDuJoErP) {
        SaDuJoErModulo saDuJoErM = saDuJoErP.getModulo();
        SaDuJoErTarjetaEmisora saDuJoErEmisora = saDuJoErP.getEmisora();
        SaDuJoErTarjetaReceptora saDuJoErReceptora = saDuJoErP.getReceptora();
        int saDuJoErGx = Math.max(1, saDuJoErP.getModulosAncho());
        int saDuJoErGy = Math.max(1, saDuJoErP.getModulosAlto());

        int saDuJoErCabMmX = saDuJoErM.getAnchoMm() * saDuJoErGx;
        int saDuJoErCabMmY = saDuJoErM.getAltoMm() * saDuJoErGy;
        int saDuJoErPxX = saDuJoErM.getPixelesX() * saDuJoErGx;
        int saDuJoErPxY = saDuJoErM.getPixelesY() * saDuJoErGy;
        long saDuJoErPxGabinete = (long) saDuJoErPxX * saDuJoErPxY;
        int saDuJoErMaxPorPuerto = (int) Math.max(1, parametros.capacidadPuerto() / saDuJoErPxGabinete);

        int saDuJoErColumnas;
        int saDuJoErFilas;
        List<SaDuJoErGabinete> saDuJoErRecorrido;
        if (saDuJoErP.saDuJoErPorPiezas()) {
            // Pantalla por piezas: la cuadricula es el rectangulo que envuelve a todas las piezas
            saDuJoErColumnas = Math.max(1, saDuJoErP.getPiezas().stream().mapToInt(saDuJoErZ -> saDuJoErZ.getColumna() + saDuJoErZ.getAncho()).max().orElse(1));
            saDuJoErFilas = Math.max(1, saDuJoErP.getPiezas().stream().mapToInt(saDuJoErZ -> saDuJoErZ.getFila() + saDuJoErZ.getAlto()).max().orElse(1));
            saDuJoErRecorrido = SaDuJoErRecorridoPiezas.saDuJoErCalcular(saDuJoErP.getPiezas(), saDuJoErPxX, saDuJoErPxY, saDuJoErMaxPorPuerto);
        } else {
            saDuJoErColumnas = Math.max(1, (int) Math.round(saDuJoErP.getAnchoDeseadoM() * 1000 / saDuJoErCabMmX));
            saDuJoErFilas = Math.max(1, (int) Math.round(saDuJoErP.getAltoDeseadoM() * 1000 / saDuJoErCabMmY));
            saDuJoErRecorrido = SaDuJoErRecorridoCableado.saDuJoErCalcular(saDuJoErColumnas, saDuJoErFilas, saDuJoErPxX, saDuJoErPxY,
                    saDuJoErP.getSentido(), saDuJoErP.getEsquina(), saDuJoErMaxPorPuerto);
        }

        int saDuJoErResX = saDuJoErColumnas * saDuJoErPxX;
        int saDuJoErResY = saDuJoErFilas * saDuJoErPxY;
        int saDuJoErGabinetes = saDuJoErRecorrido.size();
        long saDuJoErTotalPx = saDuJoErGabinetes * saDuJoErPxGabinete;
        int saDuJoErModulos = saDuJoErGabinetes * saDuJoErGx * saDuJoErGy;
        double saDuJoErAnchoReal = saDuJoErColumnas * saDuJoErCabMmX / 1000.0;
        double saDuJoErAltoReal = saDuJoErFilas * saDuJoErCabMmY / 1000.0;
        double saDuJoErArea = saDuJoErGabinetes * (saDuJoErCabMmX / 1000.0) * (saDuJoErCabMmY / 1000.0);
        int saDuJoErPuertos = saDuJoErRecorrido.isEmpty() ? 0 : saDuJoErRecorrido.get(saDuJoErRecorrido.size() - 1).puerto();
        int[] saDuJoErPorPuerto = new int[saDuJoErPuertos];
        saDuJoErRecorrido.forEach(saDuJoErG -> saDuJoErPorPuerto[saDuJoErG.puerto() - 1]++);
        int saDuJoErMasCargado = Arrays.stream(saDuJoErPorPuerto).max().orElse(0);
        double saDuJoErCarga = saDuJoErMasCargado * saDuJoErPxGabinete / (double) parametros.capacidadPuerto();

        double saDuJoErConsumoMax = saDuJoErModulos * saDuJoErM.getConsumoMaxW();
        double saDuJoErConsumoProm = saDuJoErModulos * saDuJoErM.getConsumoPromW();
        int saDuJoErVoltaje = saDuJoErP.getVoltaje() > 0 ? saDuJoErP.getVoltaje() : 220;
        double saDuJoErCorriente = saDuJoErConsumoMax / saDuJoErVoltaje;
        int saDuJoErFuentesPorGabinete = (int) Math.ceil(
                saDuJoErGx * saDuJoErGy * saDuJoErM.getConsumoMaxW() / (parametros.potenciaFuenteW() * USO_FUENTE));
        int saDuJoErCircuitos = Math.max(1, (int) Math.ceil(saDuJoErCorriente / AMPERIOS_CIRCUITO));

        List<SaDuJoErAlerta> saDuJoErAlertas = saDuJoErRevisar(saDuJoErP, saDuJoErColumnas, saDuJoErFilas, saDuJoErAnchoReal, saDuJoErAltoReal, saDuJoErCabMmX, saDuJoErCabMmY,
                saDuJoErPxX, saDuJoErPxY, saDuJoErResX, saDuJoErResY, saDuJoErTotalPx, saDuJoErPuertos, saDuJoErMasCargado, saDuJoErCarga, saDuJoErEmisora, saDuJoErReceptora,
                saDuJoErMaxPorPuerto, saDuJoErPxGabinete);
        saDuJoErRevisarRectangulosPorPuerto(saDuJoErRecorrido, saDuJoErAlertas);

        SaDuJoErResultadoPantalla saDuJoErResultado = new SaDuJoErResultadoPantalla(saDuJoErColumnas, saDuJoErFilas, saDuJoErPxX, saDuJoErPxY, saDuJoErCabMmX, saDuJoErCabMmY,
                saDuJoErResX, saDuJoErResY, saDuJoErTotalPx, saDuJoErAnchoReal, saDuJoErAltoReal, saDuJoErArea, saDuJoErGabinetes, saDuJoErModulos,
                saDuJoErPuertos, saDuJoErEmisora.getPuertos(), saDuJoErMasCargado, saDuJoErCarga, saDuJoErConsumoMax, saDuJoErConsumoProm, saDuJoErCorriente,
                saDuJoErFuentesPorGabinete, saDuJoErFuentesPorGabinete * saDuJoErGabinetes, saDuJoErCircuitos,
                saDuJoErModulos * saDuJoErM.getPesoKg(), saDuJoErM.getPitch(), saDuJoErM.getPitch() * 3,
                List.copyOf(saDuJoErRecorrido), List.copyOf(saDuJoErAlertas), List.of());
        return saDuJoErResultado.saDuJoErConPasos(guia.saDuJoErPasos(saDuJoErP, saDuJoErResultado));
    }

    /**
     * Cada puerto envia el RECTANGULO que envuelve a sus gabinetes, no solo los gabinetes. En una figura con
     * huecos ese rectangulo puede pasar la capacidad aunque los gabinetes entren. En la prueba real del
     * 15/11/2026 un area de 1280x640 (819 200 px) en un puerto de la MCTRL300 dejo la imagen congelada con una
     * franja, aunque la relectura coincidia. Setear directo bloquea ese caso; aqui se avisa antes.
     */
    private void saDuJoErRevisarRectangulosPorPuerto(List<SaDuJoErGabinete> saDuJoErRecorrido, List<SaDuJoErAlerta> saDuJoErA) {
        java.util.Map<Integer, List<SaDuJoErGabinete>> saDuJoErPorPuerto = new java.util.TreeMap<>();
        saDuJoErRecorrido.forEach(saDuJoErG -> saDuJoErPorPuerto.computeIfAbsent(saDuJoErG.puerto(), saDuJoErK -> new ArrayList<>()).add(saDuJoErG));
        saDuJoErPorPuerto.forEach((saDuJoErPuerto, saDuJoErGs) -> {
            int saDuJoErX0 = saDuJoErGs.stream().mapToInt(SaDuJoErGabinete::x).min().orElse(0);
            int saDuJoErY0 = saDuJoErGs.stream().mapToInt(SaDuJoErGabinete::y).min().orElse(0);
            int saDuJoErX1 = saDuJoErGs.stream().mapToInt(saDuJoErG -> saDuJoErG.x() + saDuJoErG.anchoPx()).max().orElse(0);
            int saDuJoErY1 = saDuJoErGs.stream().mapToInt(saDuJoErG -> saDuJoErG.y() + saDuJoErG.altoPx()).max().orElse(0);
            long saDuJoErPx = (long) (saDuJoErX1 - saDuJoErX0) * (saDuJoErY1 - saDuJoErY0);
            if (saDuJoErPx > parametros.capacidadPuerto()) {
                saDuJoErA.add(SaDuJoErAlerta.saDuJoErAviso(String.format(Locale.ROOT,
                        "Puerto %d: sus gabinetes entran, pero el rectángulo que envía (%dx%d = %,d px) pasa los %,d px"
                                + " de un puerto. Setear directo no lo enviará a la MCTRL300: reparte las piezas en más"
                                + " puertos o configúralo en NovaLCT.",
                        saDuJoErPuerto, saDuJoErX1 - saDuJoErX0, saDuJoErY1 - saDuJoErY0, saDuJoErPx, parametros.capacidadPuerto())));
            }
        });
    }

    private List<SaDuJoErAlerta> saDuJoErRevisar(SaDuJoErProyecto saDuJoErP, int saDuJoErColumnas, int saDuJoErFilas, double saDuJoErAnchoReal, double saDuJoErAltoReal,
                                 int saDuJoErCabMmX, int saDuJoErCabMmY, int saDuJoErPxX, int saDuJoErPxY, int saDuJoErResX, int saDuJoErResY,
                                 long saDuJoErTotalPx, int saDuJoErPuertos, int saDuJoErMasCargado, double saDuJoErCarga,
                                 SaDuJoErTarjetaEmisora saDuJoErEmisora, SaDuJoErTarjetaReceptora saDuJoErReceptora,
                                 int saDuJoErMaxPorPuerto, long saDuJoErPxGabinete) {
        List<SaDuJoErAlerta> saDuJoErA = new ArrayList<>();

        if (saDuJoErPxGabinete > parametros.capacidadPuerto()) {
            saDuJoErA.add(SaDuJoErAlerta.saDuJoErError("Un solo gabinete (" + saDuJoErPxX + "x" + saDuJoErPxY + " px) supera lo que carga un puerto. "
                    + "Usa menos módulos por gabinete."));
        }
        if (saDuJoErPxX > saDuJoErReceptora.getAnchoMax() || saDuJoErPxY > saDuJoErReceptora.getAltoMax()) {
            saDuJoErA.add(SaDuJoErAlerta.saDuJoErError("El gabinete mide " + saDuJoErPxX + "x" + saDuJoErPxY + " px y la receptora " + saDuJoErReceptora.getNombre()
                    + " llega a " + saDuJoErReceptora.getAnchoMax() + "x" + saDuJoErReceptora.getAltoMax()
                    + ". Pon menos módulos por gabinete o usa otra receptora."));
        } else {
            saDuJoErA.add(SaDuJoErAlerta.saDuJoErOk("La receptora " + saDuJoErReceptora.getNombre() + " soporta el gabinete de "
                    + saDuJoErPxX + "x" + saDuJoErPxY + " px."));
        }

        if (saDuJoErPuertos > saDuJoErEmisora.getPuertos()) {
            saDuJoErA.add(SaDuJoErAlerta.saDuJoErError("Necesitas " + saDuJoErPuertos + " puertos y la " + saDuJoErEmisora.getNombre() + " tiene "
                    + saDuJoErEmisora.getPuertos() + ". Elige una emisora con más puertos."));
        } else {
            saDuJoErA.add(SaDuJoErAlerta.saDuJoErOk("Usas " + saDuJoErPuertos + " de " + saDuJoErEmisora.getPuertos() + " puertos. El más cargado lleva "
                    + saDuJoErMasCargado + " gabinetes (" + saDuJoErPct(saDuJoErCarga) + " de su capacidad)."));
            if (saDuJoErCarga > 0.95) {
                saDuJoErA.add(SaDuJoErAlerta.saDuJoErAviso("Un puerto está al " + saDuJoErPct(saDuJoErCarga) + ". Funciona, pero deja margen si puedes."));
            }
        }

        if (saDuJoErTotalPx > saDuJoErEmisora.getCapacidadPixeles()) {
            saDuJoErA.add(SaDuJoErAlerta.saDuJoErError(String.format(Locale.ROOT, "La pantalla tiene %,d px y la emisora maneja hasta %,d px.",
                    saDuJoErTotalPx, saDuJoErEmisora.getCapacidadPixeles())));
        }
        if (saDuJoErResX > saDuJoErEmisora.getAnchoMax() || saDuJoErResY > saDuJoErEmisora.getAltoMax()) {
            saDuJoErA.add(SaDuJoErAlerta.saDuJoErError("La resolución " + saDuJoErResX + "x" + saDuJoErResY + " pasa el máximo de la emisora ("
                    + saDuJoErEmisora.getAnchoMax() + " de ancho, " + saDuJoErEmisora.getAltoMax() + " de alto)."));
        }

        if (saDuJoErP.saDuJoErPorPiezas()) {
            saDuJoErRevisarPiezas(saDuJoErP, saDuJoErA);
        } else {
            double saDuJoErDifAncho = Math.abs(saDuJoErAnchoReal - saDuJoErP.getAnchoDeseadoM());
            double saDuJoErDifAlto = Math.abs(saDuJoErAltoReal - saDuJoErP.getAltoDeseadoM());
            if (saDuJoErDifAncho > TOLERANCIA_M || saDuJoErDifAlto > TOLERANCIA_M) {
                saDuJoErA.add(SaDuJoErAlerta.saDuJoErAviso(String.format(Locale.ROOT,
                        "Pediste %.2f x %.2f m; con gabinetes de %d x %d mm la medida real es %.2f x %.2f m.",
                        saDuJoErP.getAnchoDeseadoM(), saDuJoErP.getAltoDeseadoM(), saDuJoErCabMmX, saDuJoErCabMmY, saDuJoErAnchoReal, saDuJoErAltoReal)));
            } else {
                saDuJoErA.add(SaDuJoErAlerta.saDuJoErOk(String.format(Locale.ROOT, "La medida calza con los gabinetes: %.2f x %.2f m.",
                        saDuJoErAnchoReal, saDuJoErAltoReal)));
            }
        }

        int saDuJoErMaxCols = 1920 / saDuJoErPxX;
        int saDuJoErMaxFilas = 1080 / saDuJoErPxY;
        if (saDuJoErResX > 1920 || saDuJoErResY > 1080) {
            saDuJoErA.add(SaDuJoErAlerta.saDuJoErAviso("No entra en un procesador de 1920x1080: la pantalla mide " + saDuJoErResX + "x" + saDuJoErResY
                    + " px. Con este gabinete caben como máximo " + saDuJoErMaxCols + " columnas x " + saDuJoErMaxFilas
                    + " filas (" + (saDuJoErMaxCols * saDuJoErPxX) + "x" + (saDuJoErMaxFilas * saDuJoErPxY) + " px). Usa un procesador 4K o divide la pantalla."));
        } else {
            saDuJoErA.add(SaDuJoErAlerta.saDuJoErOk("Entra en un procesador de 1920x1080 (usa " + saDuJoErResX + "x" + saDuJoErResY + " px, máximo "
                    + saDuJoErMaxCols + " x " + saDuJoErMaxFilas + " gabinetes). En la PC captura desde X=0, Y=0."));
        }

        if (saDuJoErP.getModulo().getAmbiente() == SaDuJoErAmbiente.INTERIOR && saDuJoErP.getModulo().getPitch() >= 8) {
            saDuJoErA.add(SaDuJoErAlerta.saDuJoErAviso("Módulo de pitch grande marcado como interior: revisa la distancia de visión."));
        }
        if (!saDuJoErP.saDuJoErPorPiezas() && saDuJoErMaxPorPuerto < (saDuJoErP.getSentido() == SaDuJoErSentidoCableado.VERTICAL ? saDuJoErFilas : saDuJoErColumnas)) {
            saDuJoErA.add(SaDuJoErAlerta.saDuJoErAviso("Una línea completa no entra en un puerto, el zigzag se corta a la mitad. "
                    + "Prueba el otro sentido de cableado."));
        }
        return saDuJoErA;
    }

    /** Piezas encimadas o mal definidas, y resumen de la forma. */
    private void saDuJoErRevisarPiezas(SaDuJoErProyecto saDuJoErP, List<SaDuJoErAlerta> saDuJoErA) {
        List<SaDuJoErPieza> saDuJoErPiezas = saDuJoErP.getPiezas();
        boolean saDuJoErProblema = false;
        for (int saDuJoErI = 0; saDuJoErI < saDuJoErPiezas.size(); saDuJoErI++) {
            SaDuJoErPieza saDuJoErX = saDuJoErPiezas.get(saDuJoErI);
            if (saDuJoErX.getAncho() < 1 || saDuJoErX.getAlto() < 1 || saDuJoErX.getColumna() < 0 || saDuJoErX.getFila() < 0) {
                saDuJoErA.add(SaDuJoErAlerta.saDuJoErError("La pieza " + saDuJoErX.getNombre() + " tiene un tamaño o posición no válidos."));
                saDuJoErProblema = true;
            }
            for (int saDuJoErJ = saDuJoErI + 1; saDuJoErJ < saDuJoErPiezas.size(); saDuJoErJ++) {
                SaDuJoErPieza saDuJoErY = saDuJoErPiezas.get(saDuJoErJ);
                boolean saDuJoErEncima = saDuJoErX.getColumna() < saDuJoErY.getColumna() + saDuJoErY.getAncho() && saDuJoErY.getColumna() < saDuJoErX.getColumna() + saDuJoErX.getAncho()
                        && saDuJoErX.getFila() < saDuJoErY.getFila() + saDuJoErY.getAlto() && saDuJoErY.getFila() < saDuJoErX.getFila() + saDuJoErX.getAlto();
                if (saDuJoErEncima) {
                    saDuJoErA.add(SaDuJoErAlerta.saDuJoErError("Las piezas " + saDuJoErX.getNombre() + " y " + saDuJoErY.getNombre()
                            + " se enciman: comparten gabinetes. Muévelas en el editor de piezas."));
                    saDuJoErProblema = true;
                }
            }
        }
        if (!saDuJoErProblema) {
            StringBuilder saDuJoErOrden = new StringBuilder();
            for (SaDuJoErPieza saDuJoErX : saDuJoErPiezas) {
                saDuJoErOrden.append(saDuJoErOrden.isEmpty() ? "" : " → ").append(saDuJoErX.getNombre());
            }
            saDuJoErA.add(SaDuJoErAlerta.saDuJoErOk("Pantalla por piezas (" + saDuJoErPiezas.size() + "): el cable va " + saDuJoErOrden + "."));
        }
    }

    static String saDuJoErPct(double saDuJoErV) {
        return Math.round(saDuJoErV * 100) + " %";
    }
}
