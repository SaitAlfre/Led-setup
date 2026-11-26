package com.ejemplo.pantallasled.mano;

import com.ejemplo.pantallasled.mano.SaDuJoErMapaMano.SaDuJoErCelda;
import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;

import java.util.List;

/**
 * El dibujo de «Setear a mano», con los mismos colores que el prototipo: gabinetes ámbar con P:0x y #00n,
 * los de Autocompletar en plomo, vacíos rayados, pendientes punteados, cable azul (puerto 1) o verde (puerto 2)
 * y saltos en naranja punteado. Ocupa todo el espacio que le dan, sin barras de desplazamiento.
 */
public class SaDuJoErLienzoMano extends Region {

    private static final Color FONDO = Color.web("#07090c");
    private static final Color LED = Color.web("#f2b544");
    private static final Color CELDA = Color.web("#2a2113");
    private static final Color TEXTO = Color.web("#f6e6c4");
    private static final Color XY = Color.web("#b39a6a");
    private static final Color PLOMO = Color.web("#c4c9d0");
    private static final Color PLOMO_BORDE = Color.web("#8c939d");
    private static final Color PLOMO_TEXTO = Color.web("#1b2129");
    private static final Color PLOMO_XY = Color.web("#4b535e");
    private static final Color VACIO = Color.web("#10141a");
    private static final Color VACIO_RAYA = Color.web("#1e2530");
    private static final Color VACIO_TEXTO = Color.web("#55606f");
    private static final Color PENDIENTE = Color.web("#4a5464");
    private static final Color CABLE_1 = Color.web("#3d8bff");
    private static final Color CABLE_2 = Color.web("#2fbf8f");
    private static final Color SALTO = Color.web("#e3a33b");

    private final Canvas canvas = new Canvas();
    private SaDuJoErMapaMano mapa;
    private boolean detalles;

    // última disposición, para pasar de un punto del mouse a una celda
    private double x0, y0, lw, lh;

    public SaDuJoErLienzoMano() {
        getChildren().add(canvas);
        getStyleClass().add("lienzo-mano");
        Rectangle saDuJoErRecorte = new Rectangle();
        saDuJoErRecorte.widthProperty().bind(widthProperty());
        saDuJoErRecorte.heightProperty().bind(heightProperty());
        setClip(saDuJoErRecorte);
        setMinSize(200, 140);
    }

    public void saDuJoErSetMapa(SaDuJoErMapaMano saDuJoErMapa) {
        this.mapa = saDuJoErMapa;
        saDuJoErRedibujar();
    }

    public void saDuJoErSetDetalles(boolean saDuJoErDetalles) {
        this.detalles = saDuJoErDetalles;
        saDuJoErRedibujar();
    }

    @Override
    protected void layoutChildren() {
        canvas.setWidth(Math.max(1, getWidth()));
        canvas.setHeight(Math.max(1, getHeight()));
        saDuJoErRedibujar();
    }

    @Override
    protected double computePrefWidth(double saDuJoErAlto) {
        return 640;
    }

    @Override
    protected double computePrefHeight(double saDuJoErAncho) {
        return 380;
    }

    /** Celda bajo el punto (coordenadas de este nodo), o null si cae fuera de la cuadrícula. */
    public SaDuJoErCelda saDuJoErCeldaEn(double saDuJoErX, double saDuJoErY) {
        if (mapa == null || lw <= 0 || lh <= 0) {
            return null;
        }
        int saDuJoErC = (int) Math.floor((saDuJoErX - x0) / lw);
        int saDuJoErF = (int) Math.floor((saDuJoErY - y0) / lh);
        return saDuJoErC >= 0 && saDuJoErF >= 0 && saDuJoErC < mapa.saDuJoErColumnas() && saDuJoErF < mapa.saDuJoErFilas() ? new SaDuJoErCelda(saDuJoErC, saDuJoErF) : null;
    }

    /** Centro de una celda en coordenadas de este nodo (lo usan las pruebas de interfaz). */
    public double[] saDuJoErCentroDe(SaDuJoErCelda saDuJoErK) {
        return new double[]{x0 + (saDuJoErK.c() + .5) * lw, y0 + (saDuJoErK.f() + .5) * lh};
    }

    public void saDuJoErRedibujar() {
        GraphicsContext saDuJoErG = canvas.getGraphicsContext2D();
        double saDuJoErW = canvas.getWidth();
        double saDuJoErH = canvas.getHeight();
        saDuJoErG.setFill(FONDO);
        saDuJoErG.fillRect(0, 0, saDuJoErW, saDuJoErH);
        if (mapa == null) {
            return;
        }
        int saDuJoErCols = mapa.saDuJoErColumnas();
        int saDuJoErFilas = mapa.saDuJoErFilas();
        double saDuJoErAr = (double) mapa.saDuJoErPxAlto() / mapa.saDuJoErPxAncho();
        double saDuJoErPad = 28;
        lw = Math.min(Math.min((saDuJoErW - 2 * saDuJoErPad) / saDuJoErCols, (saDuJoErH - 2 * saDuJoErPad) / (saDuJoErFilas * saDuJoErAr)), 170);
        lw = Math.max(lw, 4);
        lh = lw * saDuJoErAr;
        double saDuJoErLado = Math.min(lw, lh);
        x0 = (saDuJoErW - lw * saDuJoErCols) / 2;
        y0 = (saDuJoErH - lh * saDuJoErFilas) / 2;

        SaDuJoErMapaMano.SaDuJoErRevision saDuJoErR = mapa.saDuJoErRevisar();
        List<SaDuJoErCelda> saDuJoErRuta = saDuJoErR.ruta();

        // vacíos: rayados y con la palabra «vacío»
        for (SaDuJoErCelda saDuJoErK : mapa.saDuJoErVacias()) {
            double saDuJoErX = x0 + saDuJoErK.c() * lw;
            double saDuJoErY = y0 + saDuJoErK.f() * lh;
            saDuJoErG.save();
            saDuJoErG.beginPath();
            saDuJoErG.rect(saDuJoErX + 2, saDuJoErY + 2, lw - 4, lh - 4);
            saDuJoErG.clip();
            saDuJoErG.setFill(VACIO);
            saDuJoErG.fillRect(saDuJoErX, saDuJoErY, lw, lh);
            saDuJoErG.setStroke(VACIO_RAYA);
            saDuJoErG.setLineWidth(1);
            for (double saDuJoErD = -lh; saDuJoErD < lw; saDuJoErD += 10) {
                saDuJoErG.strokeLine(saDuJoErX + saDuJoErD, saDuJoErY + lh, saDuJoErX + saDuJoErD + lh, saDuJoErY);
            }
            saDuJoErG.restore();
            saDuJoErG.setFill(VACIO_TEXTO);
            saDuJoErG.setTextAlign(TextAlignment.CENTER);
            saDuJoErG.setTextBaseline(VPos.CENTER);
            saDuJoErG.setFont(Font.font("System", FontWeight.MEDIUM, Math.max(10, Math.round(saDuJoErLado * .13))));
            saDuJoErG.fillText("vacío", saDuJoErX + lw / 2, saDuJoErY + lh / 2);
        }

        // pendientes: punteados
        saDuJoErG.setStroke(PENDIENTE);
        saDuJoErG.setLineWidth(1.5);
        saDuJoErG.setLineDashes(5, 5);
        for (SaDuJoErCelda saDuJoErK : saDuJoErR.faltan()) {
            saDuJoErG.strokeRect(x0 + saDuJoErK.c() * lw + 3, y0 + saDuJoErK.f() * lh + 3, lw - 6, lh - 6);
        }
        saDuJoErG.setLineDashes();

        // gabinetes numerados: primero las cajas, después el cable y encima los textos (el cable no tapa el número)
        for (SaDuJoErCelda saDuJoErK : saDuJoErRuta) {
            double saDuJoErX = x0 + saDuJoErK.c() * lw;
            double saDuJoErY = y0 + saDuJoErK.f() * lh;
            boolean saDuJoErGris = mapa.saDuJoErEsAutocompletada(saDuJoErK);
            saDuJoErG.setFill(saDuJoErGris ? PLOMO : CELDA);
            saDuJoErG.fillRect(saDuJoErX + 2, saDuJoErY + 2, lw - 4, lh - 4);
            saDuJoErG.setStroke(saDuJoErGris ? PLOMO_BORDE : LED);
            saDuJoErG.setLineWidth(saDuJoErGris ? 1.5 : 2);
            saDuJoErG.strokeRect(saDuJoErX + 2, saDuJoErY + 2, lw - 4, lh - 4);
        }

        // cable: azul en el puerto 1, verde en el 2; los saltos en naranja punteado
        if (!saDuJoErRuta.isEmpty()) {
            saDuJoErG.setLineWidth(3);
            for (int saDuJoErI = 1; saDuJoErI < saDuJoErRuta.size(); saDuJoErI++) {
                Color saDuJoErCol = saDuJoErR.saDuJoErPuertoDe(saDuJoErI) == 1 ? CABLE_1 : CABLE_2;
                double[] saDuJoErB = saDuJoErPunto(saDuJoErRuta.get(saDuJoErI), saDuJoErLado);
                if (saDuJoErI == saDuJoErR.nPrim()) {
                    saDuJoErG.setFill(saDuJoErCol);
                    saDuJoErG.fillOval(saDuJoErB[0] - 7, saDuJoErB[1] - 7, 14, 14);
                    continue;
                }
                SaDuJoErCelda saDuJoErA0 = saDuJoErRuta.get(saDuJoErI - 1);
                SaDuJoErCelda saDuJoErB0 = saDuJoErRuta.get(saDuJoErI);
                boolean saDuJoErSalto = Math.abs(saDuJoErA0.c() - saDuJoErB0.c()) + Math.abs(saDuJoErA0.f() - saDuJoErB0.f()) != 1;
                saDuJoErG.setStroke(saDuJoErSalto ? SALTO : saDuJoErCol);
                if (saDuJoErSalto) {
                    saDuJoErG.setLineDashes(8, 6);
                } else {
                    saDuJoErG.setLineDashes();
                }
                double[] saDuJoErA = saDuJoErPunto(saDuJoErA0, saDuJoErLado);
                saDuJoErG.strokeLine(saDuJoErA[0], saDuJoErA[1], saDuJoErB[0], saDuJoErB[1]);
            }
            saDuJoErG.setLineDashes();
            double[] saDuJoErP0 = saDuJoErPunto(saDuJoErRuta.get(0), saDuJoErLado);
            saDuJoErG.setFill(saDuJoErR.saDuJoErPuertoDe(0) == 1 ? CABLE_1 : CABLE_2);
            saDuJoErG.fillOval(saDuJoErP0[0] - 7, saDuJoErP0[1] - 7, 14, 14);
        }

        Font saDuJoErFPuerto = Font.font("Monospaced", FontWeight.MEDIUM, Math.max(8, Math.round(saDuJoErLado * .16)));
        Font saDuJoErFNumero = Font.font("Monospaced", FontWeight.BOLD, Math.max(9, Math.round(saDuJoErLado * .2)));
        Font saDuJoErFXY = Font.font("Monospaced", FontWeight.MEDIUM, Math.max(9, Math.round(saDuJoErLado * .1)));
        for (int saDuJoErI = 0; saDuJoErI < saDuJoErRuta.size(); saDuJoErI++) {
            SaDuJoErCelda saDuJoErK = saDuJoErRuta.get(saDuJoErI);
            double saDuJoErX = x0 + saDuJoErK.c() * lw;
            double saDuJoErY = y0 + saDuJoErK.f() * lh;
            boolean saDuJoErGris = mapa.saDuJoErEsAutocompletada(saDuJoErK);
            saDuJoErG.setFill(saDuJoErGris ? PLOMO_TEXTO : TEXTO);
            saDuJoErG.setTextAlign(TextAlignment.CENTER);
            saDuJoErG.setTextBaseline(VPos.BASELINE);
            if (saDuJoErLado >= 30) {
                saDuJoErG.setFont(saDuJoErFPuerto);
                saDuJoErG.fillText("P:0" + saDuJoErR.saDuJoErPuertoDe(saDuJoErI), saDuJoErX + lw / 2, saDuJoErY + lh / 2 - saDuJoErLado * .06);
            }
            saDuJoErG.setFont(saDuJoErFNumero);
            saDuJoErG.fillText(String.format("#%03d", saDuJoErR.saDuJoErOrdenEnPuerto(saDuJoErI)), saDuJoErX + lw / 2, saDuJoErY + lh / 2 + saDuJoErLado * .2);
            if (detalles && saDuJoErLado >= 56) {
                saDuJoErG.setFill(saDuJoErGris ? PLOMO_XY : XY);
                saDuJoErG.setTextAlign(TextAlignment.LEFT);
                saDuJoErG.setFont(saDuJoErFXY);
                saDuJoErG.fillText("X" + saDuJoErK.c() * mapa.saDuJoErPxAncho() + " Y" + saDuJoErK.f() * mapa.saDuJoErPxAlto(), saDuJoErX + 7,
                        saDuJoErY + 6 + Math.max(9, Math.round(saDuJoErLado * .1)));
            }
        }
    }

    private double[] saDuJoErPunto(SaDuJoErCelda saDuJoErK, double saDuJoErLado) {
        return new double[]{x0 + saDuJoErK.c() * lw + lw / 2, y0 + saDuJoErK.f() * lh + lh / 2 + saDuJoErLado * .36};
    }
}
