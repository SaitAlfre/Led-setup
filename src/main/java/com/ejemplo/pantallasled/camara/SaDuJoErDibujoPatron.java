package com.ejemplo.pantallasled.camara;

import org.opencv.core.CvType;
import org.opencv.core.Mat;
import org.opencv.core.MatOfByte;
import org.opencv.core.Point;
import org.opencv.core.Rect;
import org.opencv.core.Scalar;
import org.opencv.core.Size;
import org.opencv.imgcodecs.Imgcodecs;
import org.opencv.imgproc.Imgproc;
import org.opencv.objdetect.Dictionary;
import org.opencv.objdetect.Objdetect;

import java.util.Collection;
import java.util.Map;

/**
 * Dibuja lo que se ve en el LED durante la deteccion por camara. Todo se dibuja en el video que la PC manda a
 * la emisora (no se escribe nada en la tarjeta para cambiar de dibujo).
 * <p>
 * Las marcas usan un gris configurable en vez de blanco a tope: asi la camara no se encandila aunque el brillo
 * de la pantalla este alto.
 */
public final class SaDuJoErDibujoPatron {

    /** Diccionario de marcas: 4x4 bits, 250 marcas. Celdas grandes = se leen desde lejos y con reflejos. */
    public static final int DICCIONARIO = Objdetect.DICT_4X4_250;

    private static final Scalar[] COLOR_PUERTO = {
            new Scalar(0, 170, 255), new Scalar(60, 60, 255), new Scalar(80, 220, 80), new Scalar(255, 200, 0),
            new Scalar(255, 90, 200), new Scalar(0, 230, 230), new Scalar(255, 255, 255), new Scalar(160, 160, 255)};

    private SaDuJoErDibujoPatron() {
    }

    public static Dictionary saDuJoErDiccionario() {
        SaDuJoErOpenCvLocal.saDuJoErCargar();
        return Objdetect.getPredefinedDictionary(DICCIONARIO);
    }

    /** Franja de arriba del gabinete reservada para el texto «P:01 #009» (0 si el gabinete es chico). */
    static int saDuJoErFranjaTexto(int saDuJoErAncho, int saDuJoErAlto) {
        return saDuJoErAlto >= 64 && saDuJoErAncho >= 64 ? Math.round(saDuJoErAlto * 0.2f) : 0;
    }

    /** Zona clara alrededor de la marca (la deteccion necesita un borde claro). Relativa al gabinete. */
    public static Rect saDuJoErZonaClara(int saDuJoErAncho, int saDuJoErAlto) {
        int saDuJoErFranja = saDuJoErFranjaTexto(saDuJoErAncho, saDuJoErAlto);
        int saDuJoErMargen = Math.max(2, Math.min(saDuJoErAncho, saDuJoErAlto) / 32);
        int saDuJoErQ = Math.max(8, Math.min(saDuJoErAncho, saDuJoErAlto - saDuJoErFranja) - 2 * saDuJoErMargen);
        int saDuJoErX = (saDuJoErAncho - saDuJoErQ) / 2;
        int saDuJoErY = saDuJoErFranja + (saDuJoErAlto - saDuJoErFranja - saDuJoErQ) / 2;
        return new Rect(saDuJoErX, saDuJoErY, saDuJoErQ, saDuJoErQ);
    }

    /** Cuadro de la marca ArUco dentro del gabinete (relativo a su esquina superior izquierda). */
    public static Rect saDuJoErCuadroMarca(int saDuJoErAncho, int saDuJoErAlto) {
        Rect saDuJoErZ = saDuJoErZonaClara(saDuJoErAncho, saDuJoErAlto);
        int saDuJoErM = Math.max(6, Math.round(saDuJoErZ.width * 0.78f));
        return new Rect(saDuJoErZ.x + (saDuJoErZ.width - saDuJoErM) / 2, saDuJoErZ.y + (saDuJoErZ.height - saDuJoErM) / 2, saDuJoErM, saDuJoErM);
    }

    /** Patron de numeracion: en cada gabinete su texto y su marca. */
    public static Mat saDuJoErNumeracion(int saDuJoErAnchoVideo, int saDuJoErAltoVideo, Collection<SaDuJoErCasilla> saDuJoErCasillas, int saDuJoErGris) {
        SaDuJoErOpenCvLocal.saDuJoErCargar();
        Mat saDuJoErImg = Mat.zeros(saDuJoErAltoVideo, saDuJoErAnchoVideo, CvType.CV_8UC3);
        Dictionary saDuJoErDic = saDuJoErDiccionario();
        double saDuJoErF = saDuJoErGris / 255.0;
        for (SaDuJoErCasilla saDuJoErC : saDuJoErCasillas) {
            Rect saDuJoErZ = saDuJoErZonaClara(saDuJoErC.ancho(), saDuJoErC.alto());
            Rect saDuJoErM = saDuJoErCuadroMarca(saDuJoErC.ancho(), saDuJoErC.alto());
            Imgproc.rectangle(saDuJoErImg, new Rect(saDuJoErC.x() + saDuJoErZ.x, saDuJoErC.y() + saDuJoErZ.y, saDuJoErZ.width, saDuJoErZ.height), saDuJoErGris(saDuJoErGris), -1);
            Mat saDuJoErMarca = new Mat();
            Objdetect.generateImageMarker(saDuJoErDic, saDuJoErC.idMarca(), saDuJoErM.width, saDuJoErMarca, 1);
            Mat saDuJoErEscalada = new Mat();
            saDuJoErMarca.convertTo(saDuJoErEscalada, CvType.CV_8U, saDuJoErF);
            Mat saDuJoErColor = new Mat();
            Imgproc.cvtColor(saDuJoErEscalada, saDuJoErColor, Imgproc.COLOR_GRAY2BGR);
            saDuJoErColor.copyTo(saDuJoErImg.submat(new Rect(saDuJoErC.x() + saDuJoErM.x, saDuJoErC.y() + saDuJoErM.y, saDuJoErM.width, saDuJoErM.height)));
            int saDuJoErFranja = saDuJoErFranjaTexto(saDuJoErC.ancho(), saDuJoErC.alto());
            if (saDuJoErFranja > 0) {
                saDuJoErTexto(saDuJoErImg, saDuJoErC.saDuJoErEtiqueta(), new Rect(saDuJoErC.x(), saDuJoErC.y(), saDuJoErC.ancho(), saDuJoErFranja), saDuJoErColor(saDuJoErC.puerto(), saDuJoErF));
            }
        }
        return saDuJoErImg;
    }

    /** Modo destello: todo negro menos un gabinete, pintado entero. */
    public static Mat saDuJoErDestello(int saDuJoErAnchoVideo, int saDuJoErAltoVideo, SaDuJoErCasilla saDuJoErC, int saDuJoErGris) {
        SaDuJoErOpenCvLocal.saDuJoErCargar();
        Mat saDuJoErImg = Mat.zeros(saDuJoErAltoVideo, saDuJoErAnchoVideo, CvType.CV_8UC3);
        if (saDuJoErC != null) {
            Imgproc.rectangle(saDuJoErImg, new Rect(saDuJoErC.x(), saDuJoErC.y(), saDuJoErC.ancho(), saDuJoErC.alto()), saDuJoErGris(saDuJoErGris), -1);
        }
        return saDuJoErImg;
    }

    /**
     * Patron para comprobar el mapa final: cada gabinete en su posicion definitiva con su borde y su numero.
     * Si el seteo esta bien, los numeros se leen derechos y los bordes forman una cuadricula continua.
     *
     * @param posiciones clave "puerto:indice" → {x, y} absolutos del mapa final
     */
    public static Mat saDuJoErComprobacion(int saDuJoErAnchoVideo, int saDuJoErAltoVideo, Collection<SaDuJoErCasilla> saDuJoErCasillas,
                                   Map<String, int[]> saDuJoErPosiciones, int saDuJoErGris) {
        SaDuJoErOpenCvLocal.saDuJoErCargar();
        Mat saDuJoErImg = Mat.zeros(saDuJoErAltoVideo, saDuJoErAnchoVideo, CvType.CV_8UC3);
        double saDuJoErF = saDuJoErGris / 255.0;
        for (SaDuJoErCasilla saDuJoErC : saDuJoErCasillas) {
            int[] saDuJoErXy = saDuJoErPosiciones.get(SaDuJoErMapaDesdeCeldas.saDuJoErClave(saDuJoErC.puerto(), saDuJoErC.indice()));
            if (saDuJoErXy == null) {
                continue;
            }
            Rect saDuJoErR = new Rect(saDuJoErXy[0], saDuJoErXy[1], saDuJoErC.ancho(), saDuJoErC.alto());
            Imgproc.rectangle(saDuJoErImg, saDuJoErR, saDuJoErColor(saDuJoErC.puerto(), saDuJoErF), Math.max(2, saDuJoErC.ancho() / 40));
            saDuJoErTexto(saDuJoErImg, String.format("P:%02d", saDuJoErC.puerto() + 1), new Rect(saDuJoErR.x, saDuJoErR.y + saDuJoErR.height / 6, saDuJoErR.width, saDuJoErR.height / 3), saDuJoErColor(saDuJoErC.puerto(), saDuJoErF));
            saDuJoErTexto(saDuJoErImg, String.format("#%03d", saDuJoErC.indice() + 1), new Rect(saDuJoErR.x, saDuJoErR.y + saDuJoErR.height / 2, saDuJoErR.width, saDuJoErR.height / 3), saDuJoErColor(saDuJoErC.puerto(), saDuJoErF));
        }
        return saDuJoErImg;
    }

    /** PNG en memoria (para mostrarlo en JavaFX o guardarlo como evidencia). */
    public static byte[] saDuJoErPng(Mat saDuJoErImg) {
        MatOfByte saDuJoErBuf = new MatOfByte();
        Imgcodecs.imencode(".png", saDuJoErImg, saDuJoErBuf);
        return saDuJoErBuf.toArray();
    }

    private static Scalar saDuJoErGris(int saDuJoErG) {
        return new Scalar(saDuJoErG, saDuJoErG, saDuJoErG);
    }

    private static Scalar saDuJoErColor(int saDuJoErPuerto, double saDuJoErF) {
        Scalar saDuJoErC = COLOR_PUERTO[saDuJoErPuerto % COLOR_PUERTO.length];
        return new Scalar(saDuJoErC.val[0] * saDuJoErF, saDuJoErC.val[1] * saDuJoErF, saDuJoErC.val[2] * saDuJoErF);
    }

    /** Escribe el texto centrado y lo mas grande posible dentro del rectangulo. */
    private static void saDuJoErTexto(Mat saDuJoErImg, String saDuJoErT, Rect saDuJoErR, Scalar saDuJoErColor) {
        int saDuJoErFuente = Imgproc.FONT_HERSHEY_SIMPLEX;
        int saDuJoErGrosor = Math.max(1, saDuJoErR.height / 10);
        int[] saDuJoErBase = new int[1];
        Size saDuJoErS = Imgproc.getTextSize(saDuJoErT, saDuJoErFuente, 1.0, saDuJoErGrosor, saDuJoErBase);
        double saDuJoErEscala = Math.min((saDuJoErR.width * 0.9) / saDuJoErS.width, (saDuJoErR.height * 0.7) / saDuJoErS.height);
        if (saDuJoErEscala <= 0.05) {
            return;
        }
        Size saDuJoErS2 = Imgproc.getTextSize(saDuJoErT, saDuJoErFuente, saDuJoErEscala, saDuJoErGrosor, saDuJoErBase);
        Point saDuJoErP = new Point(saDuJoErR.x + (saDuJoErR.width - saDuJoErS2.width) / 2, saDuJoErR.y + (saDuJoErR.height + saDuJoErS2.height) / 2);
        Imgproc.putText(saDuJoErImg, saDuJoErT, saDuJoErP, saDuJoErFuente, saDuJoErEscala, saDuJoErColor, saDuJoErGrosor, Imgproc.LINE_AA);
    }
}
