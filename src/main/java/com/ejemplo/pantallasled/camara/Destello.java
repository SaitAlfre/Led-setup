package com.ejemplo.pantallasled.camara;

import org.opencv.core.Core;
import org.opencv.core.Mat;
import org.opencv.core.MatOfPoint;
import org.opencv.core.Point;
import org.opencv.core.Size;
import org.opencv.imgproc.Imgproc;
import org.opencv.imgproc.Moments;

import java.util.ArrayList;
import java.util.List;

/**
 * Modo destello: cuando una marca no se puede leer (sol de frente, reflejo), la app apaga todo, enciende SOLO
 * ese gabinete y compara la foto con luz contra la foto sin luz. El unico lugar que cambio es ese gabinete.
 * No hace falta leer nada, solo ver que algo se encendio. Se usa con la webcam (misma posicion que la foto).
 */
public final class Destello {

    private Destello() {
    }

    /**
     * Centro de la zona que se encendio, o null si no cambio nada claro.
     *
     * @param sinLuz foto con todo el LED en negro
     * @param conLuz foto con solo un gabinete encendido
     */
    public static Point ubicar(Mat sinLuz, Mat conLuz) {
        OpenCvLocal.cargar();
        Mat a = gris(sinLuz);
        Mat b = gris(conLuz);
        Mat dif = new Mat();
        Core.subtract(b, a, dif);       // solo lo que se hizo MAS claro
        Imgproc.GaussianBlur(dif, dif, new Size(9, 9), 0);
        Mat bin = new Mat();
        double umbral = Imgproc.threshold(dif, bin, 0, 255, Imgproc.THRESH_BINARY | Imgproc.THRESH_OTSU);
        if (umbral < 12) {
            return null;                // no hubo cambio suficiente
        }
        List<MatOfPoint> contornos = new ArrayList<>();
        Imgproc.findContours(bin, contornos, new Mat(), Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE);
        MatOfPoint mayor = null;
        double area = 0;
        for (MatOfPoint c : contornos) {
            double ar = Imgproc.contourArea(c);
            if (ar > area) {
                area = ar;
                mayor = c;
            }
        }
        if (mayor == null || area < 30) {
            return null;
        }
        Moments m = Imgproc.moments(mayor);
        return new Point(m.m10 / m.m00, m.m01 / m.m00);
    }

    private static Mat gris(Mat img) {
        Mat g = new Mat();
        if (img.channels() == 1) {
            img.copyTo(g);
        } else {
            Imgproc.cvtColor(img, g, Imgproc.COLOR_BGR2GRAY);
        }
        return g;
    }
}
