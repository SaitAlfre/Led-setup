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
public final class SaDuJoErDestello {

    private SaDuJoErDestello() {
    }

    /**
     * Centro de la zona que se encendio, o null si no cambio nada claro.
     *
     * @param sinLuz foto con todo el LED en negro
     * @param conLuz foto con solo un gabinete encendido
     */
    public static Point saDuJoErUbicar(Mat saDuJoErSinLuz, Mat saDuJoErConLuz) {
        SaDuJoErOpenCvLocal.saDuJoErCargar();
        Mat saDuJoErA = saDuJoErGris(saDuJoErSinLuz);
        Mat saDuJoErB = saDuJoErGris(saDuJoErConLuz);
        Mat saDuJoErDif = new Mat();
        Core.subtract(saDuJoErB, saDuJoErA, saDuJoErDif);       // solo lo que se hizo MAS claro
        Imgproc.GaussianBlur(saDuJoErDif, saDuJoErDif, new Size(9, 9), 0);
        Mat saDuJoErBin = new Mat();
        double saDuJoErUmbral = Imgproc.threshold(saDuJoErDif, saDuJoErBin, 0, 255, Imgproc.THRESH_BINARY | Imgproc.THRESH_OTSU);
        if (saDuJoErUmbral < 12) {
            return null;                // no hubo cambio suficiente
        }
        List<MatOfPoint> saDuJoErContornos = new ArrayList<>();
        Imgproc.findContours(saDuJoErBin, saDuJoErContornos, new Mat(), Imgproc.RETR_EXTERNAL, Imgproc.CHAIN_APPROX_SIMPLE);
        MatOfPoint saDuJoErMayor = null;
        double saDuJoErArea = 0;
        for (MatOfPoint saDuJoErC : saDuJoErContornos) {
            double saDuJoErAr = Imgproc.contourArea(saDuJoErC);
            if (saDuJoErAr > saDuJoErArea) {
                saDuJoErArea = saDuJoErAr;
                saDuJoErMayor = saDuJoErC;
            }
        }
        if (saDuJoErMayor == null || saDuJoErArea < 30) {
            return null;
        }
        Moments saDuJoErM = Imgproc.moments(saDuJoErMayor);
        return new Point(saDuJoErM.m10 / saDuJoErM.m00, saDuJoErM.m01 / saDuJoErM.m00);
    }

    private static Mat saDuJoErGris(Mat saDuJoErImg) {
        Mat saDuJoErG = new Mat();
        if (saDuJoErImg.channels() == 1) {
            saDuJoErImg.copyTo(saDuJoErG);
        } else {
            Imgproc.cvtColor(saDuJoErImg, saDuJoErG, Imgproc.COLOR_BGR2GRAY);
        }
        return saDuJoErG;
    }
}
