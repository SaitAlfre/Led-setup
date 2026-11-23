package com.ejemplo.pantallasled.mano;

import com.ejemplo.pantallasled.mano.MapaMano.Celda;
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
public class LienzoMano extends Region {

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
    private MapaMano mapa;
    private boolean detalles;

    // última disposición, para pasar de un punto del mouse a una celda
    private double x0, y0, lw, lh;

    public LienzoMano() {
        getChildren().add(canvas);
        getStyleClass().add("lienzo-mano");
        Rectangle recorte = new Rectangle();
        recorte.widthProperty().bind(widthProperty());
        recorte.heightProperty().bind(heightProperty());
        setClip(recorte);
        setMinSize(200, 140);
    }

    public void setMapa(MapaMano mapa) {
        this.mapa = mapa;
        redibujar();
    }

    public void setDetalles(boolean detalles) {
        this.detalles = detalles;
        redibujar();
    }

    @Override
    protected void layoutChildren() {
        canvas.setWidth(Math.max(1, getWidth()));
        canvas.setHeight(Math.max(1, getHeight()));
        redibujar();
    }

    @Override
    protected double computePrefWidth(double alto) {
        return 640;
    }

    @Override
    protected double computePrefHeight(double ancho) {
        return 380;
    }

    /** Celda bajo el punto (coordenadas de este nodo), o null si cae fuera de la cuadrícula. */
    public Celda celdaEn(double x, double y) {
        if (mapa == null || lw <= 0 || lh <= 0) {
            return null;
        }
        int c = (int) Math.floor((x - x0) / lw);
        int f = (int) Math.floor((y - y0) / lh);
        return c >= 0 && f >= 0 && c < mapa.columnas() && f < mapa.filas() ? new Celda(c, f) : null;
    }

    /** Centro de una celda en coordenadas de este nodo (lo usan las pruebas de interfaz). */
    public double[] centroDe(Celda k) {
        return new double[]{x0 + (k.c() + .5) * lw, y0 + (k.f() + .5) * lh};
    }

    public void redibujar() {
        GraphicsContext g = canvas.getGraphicsContext2D();
        double w = canvas.getWidth();
        double h = canvas.getHeight();
        g.setFill(FONDO);
        g.fillRect(0, 0, w, h);
        if (mapa == null) {
            return;
        }
        int cols = mapa.columnas();
        int filas = mapa.filas();
        double ar = (double) mapa.pxAlto() / mapa.pxAncho();
        double pad = 28;
        lw = Math.min(Math.min((w - 2 * pad) / cols, (h - 2 * pad) / (filas * ar)), 170);
        lw = Math.max(lw, 4);
        lh = lw * ar;
        double lado = Math.min(lw, lh);
        x0 = (w - lw * cols) / 2;
        y0 = (h - lh * filas) / 2;

        MapaMano.Revision r = mapa.revisar();
        List<Celda> ruta = r.ruta();

        // vacíos: rayados y con la palabra «vacío»
        for (Celda k : mapa.vacias()) {
            double x = x0 + k.c() * lw;
            double y = y0 + k.f() * lh;
            g.save();
            g.beginPath();
            g.rect(x + 2, y + 2, lw - 4, lh - 4);
            g.clip();
            g.setFill(VACIO);
            g.fillRect(x, y, lw, lh);
            g.setStroke(VACIO_RAYA);
            g.setLineWidth(1);
            for (double d = -lh; d < lw; d += 10) {
                g.strokeLine(x + d, y + lh, x + d + lh, y);
            }
            g.restore();
            g.setFill(VACIO_TEXTO);
            g.setTextAlign(TextAlignment.CENTER);
            g.setTextBaseline(VPos.CENTER);
            g.setFont(Font.font("System", FontWeight.MEDIUM, Math.max(10, Math.round(lado * .13))));
            g.fillText("vacío", x + lw / 2, y + lh / 2);
        }

        // pendientes: punteados
        g.setStroke(PENDIENTE);
        g.setLineWidth(1.5);
        g.setLineDashes(5, 5);
        for (Celda k : r.faltan()) {
            g.strokeRect(x0 + k.c() * lw + 3, y0 + k.f() * lh + 3, lw - 6, lh - 6);
        }
        g.setLineDashes();

        // gabinetes numerados: primero las cajas, después el cable y encima los textos (el cable no tapa el número)
        for (Celda k : ruta) {
            double x = x0 + k.c() * lw;
            double y = y0 + k.f() * lh;
            boolean gris = mapa.esAutocompletada(k);
            g.setFill(gris ? PLOMO : CELDA);
            g.fillRect(x + 2, y + 2, lw - 4, lh - 4);
            g.setStroke(gris ? PLOMO_BORDE : LED);
            g.setLineWidth(gris ? 1.5 : 2);
            g.strokeRect(x + 2, y + 2, lw - 4, lh - 4);
        }

        // cable: azul en el puerto 1, verde en el 2; los saltos en naranja punteado
        if (!ruta.isEmpty()) {
            g.setLineWidth(3);
            for (int i = 1; i < ruta.size(); i++) {
                Color col = r.puertoDe(i) == 1 ? CABLE_1 : CABLE_2;
                double[] b = punto(ruta.get(i), lado);
                if (i == r.nPrim()) {
                    g.setFill(col);
                    g.fillOval(b[0] - 7, b[1] - 7, 14, 14);
                    continue;
                }
                Celda a0 = ruta.get(i - 1);
                Celda b0 = ruta.get(i);
                boolean salto = Math.abs(a0.c() - b0.c()) + Math.abs(a0.f() - b0.f()) != 1;
                g.setStroke(salto ? SALTO : col);
                if (salto) {
                    g.setLineDashes(8, 6);
                } else {
                    g.setLineDashes();
                }
                double[] a = punto(a0, lado);
                g.strokeLine(a[0], a[1], b[0], b[1]);
            }
            g.setLineDashes();
            double[] p0 = punto(ruta.get(0), lado);
            g.setFill(r.puertoDe(0) == 1 ? CABLE_1 : CABLE_2);
            g.fillOval(p0[0] - 7, p0[1] - 7, 14, 14);
        }

        Font fPuerto = Font.font("Monospaced", FontWeight.MEDIUM, Math.max(8, Math.round(lado * .16)));
        Font fNumero = Font.font("Monospaced", FontWeight.BOLD, Math.max(9, Math.round(lado * .2)));
        Font fXY = Font.font("Monospaced", FontWeight.MEDIUM, Math.max(9, Math.round(lado * .1)));
        for (int i = 0; i < ruta.size(); i++) {
            Celda k = ruta.get(i);
            double x = x0 + k.c() * lw;
            double y = y0 + k.f() * lh;
            boolean gris = mapa.esAutocompletada(k);
            g.setFill(gris ? PLOMO_TEXTO : TEXTO);
            g.setTextAlign(TextAlignment.CENTER);
            g.setTextBaseline(VPos.BASELINE);
            if (lado >= 30) {
                g.setFont(fPuerto);
                g.fillText("P:0" + r.puertoDe(i), x + lw / 2, y + lh / 2 - lado * .06);
            }
            g.setFont(fNumero);
            g.fillText(String.format("#%03d", r.ordenEnPuerto(i)), x + lw / 2, y + lh / 2 + lado * .2);
            if (detalles && lado >= 56) {
                g.setFill(gris ? PLOMO_XY : XY);
                g.setTextAlign(TextAlignment.LEFT);
                g.setFont(fXY);
                g.fillText("X" + k.c() * mapa.pxAncho() + " Y" + k.f() * mapa.pxAlto(), x + 7,
                        y + 6 + Math.max(9, Math.round(lado * .1)));
            }
        }
    }

    private double[] punto(Celda k, double lado) {
        return new double[]{x0 + k.c() * lw + lw / 2, y0 + k.f() * lh + lh / 2 + lado * .36};
    }
}
