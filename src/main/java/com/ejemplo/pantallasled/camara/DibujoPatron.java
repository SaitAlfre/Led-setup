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
public final class DibujoPatron {

    /** Diccionario de marcas: 4x4 bits, 250 marcas. Celdas grandes = se leen desde lejos y con reflejos. */
    public static final int DICCIONARIO = Objdetect.DICT_4X4_250;

    private static final Scalar[] COLOR_PUERTO = {
            new Scalar(0, 170, 255), new Scalar(60, 60, 255), new Scalar(80, 220, 80), new Scalar(255, 200, 0),
            new Scalar(255, 90, 200), new Scalar(0, 230, 230), new Scalar(255, 255, 255), new Scalar(160, 160, 255)};

    private DibujoPatron() {
    }

    public static Dictionary diccionario() {
        OpenCvLocal.cargar();
        return Objdetect.getPredefinedDictionary(DICCIONARIO);
    }

    /** Franja de arriba del gabinete reservada para el texto «P:01 #009» (0 si el gabinete es chico). */
    static int franjaTexto(int ancho, int alto) {
        return alto >= 64 && ancho >= 64 ? Math.round(alto * 0.2f) : 0;
    }

    /** Zona clara alrededor de la marca (la deteccion necesita un borde claro). Relativa al gabinete. */
    public static Rect zonaClara(int ancho, int alto) {
        int franja = franjaTexto(ancho, alto);
        int margen = Math.max(2, Math.min(ancho, alto) / 32);
        int q = Math.max(8, Math.min(ancho, alto - franja) - 2 * margen);
        int x = (ancho - q) / 2;
        int y = franja + (alto - franja - q) / 2;
        return new Rect(x, y, q, q);
    }

    /** Cuadro de la marca ArUco dentro del gabinete (relativo a su esquina superior izquierda). */
    public static Rect cuadroMarca(int ancho, int alto) {
        Rect z = zonaClara(ancho, alto);
        int m = Math.max(6, Math.round(z.width * 0.78f));
        return new Rect(z.x + (z.width - m) / 2, z.y + (z.height - m) / 2, m, m);
    }

    /** Patron de numeracion: en cada gabinete su texto y su marca. */
    public static Mat numeracion(int anchoVideo, int altoVideo, Collection<Casilla> casillas, int gris) {
        OpenCvLocal.cargar();
        Mat img = Mat.zeros(altoVideo, anchoVideo, CvType.CV_8UC3);
        Dictionary dic = diccionario();
        double f = gris / 255.0;
        for (Casilla c : casillas) {
            Rect z = zonaClara(c.ancho(), c.alto());
            Rect m = cuadroMarca(c.ancho(), c.alto());
            Imgproc.rectangle(img, new Rect(c.x() + z.x, c.y() + z.y, z.width, z.height), gris(gris), -1);
            Mat marca = new Mat();
            Objdetect.generateImageMarker(dic, c.idMarca(), m.width, marca, 1);
            Mat escalada = new Mat();
            marca.convertTo(escalada, CvType.CV_8U, f);
            Mat color = new Mat();
            Imgproc.cvtColor(escalada, color, Imgproc.COLOR_GRAY2BGR);
            color.copyTo(img.submat(new Rect(c.x() + m.x, c.y() + m.y, m.width, m.height)));
            int franja = franjaTexto(c.ancho(), c.alto());
            if (franja > 0) {
                texto(img, c.etiqueta(), new Rect(c.x(), c.y(), c.ancho(), franja), color(c.puerto(), f));
            }
        }
        return img;
    }

    /** Modo destello: todo negro menos un gabinete, pintado entero. */
    public static Mat destello(int anchoVideo, int altoVideo, Casilla c, int gris) {
        OpenCvLocal.cargar();
        Mat img = Mat.zeros(altoVideo, anchoVideo, CvType.CV_8UC3);
        if (c != null) {
            Imgproc.rectangle(img, new Rect(c.x(), c.y(), c.ancho(), c.alto()), gris(gris), -1);
        }
        return img;
    }

    /**
     * Patron para comprobar el mapa final: cada gabinete en su posicion definitiva con su borde y su numero.
     * Si el seteo esta bien, los numeros se leen derechos y los bordes forman una cuadricula continua.
     *
     * @param posiciones clave "puerto:indice" → {x, y} absolutos del mapa final
     */
    public static Mat comprobacion(int anchoVideo, int altoVideo, Collection<Casilla> casillas,
                                   Map<String, int[]> posiciones, int gris) {
        OpenCvLocal.cargar();
        Mat img = Mat.zeros(altoVideo, anchoVideo, CvType.CV_8UC3);
        double f = gris / 255.0;
        for (Casilla c : casillas) {
            int[] xy = posiciones.get(MapaDesdeCeldas.clave(c.puerto(), c.indice()));
            if (xy == null) {
                continue;
            }
            Rect r = new Rect(xy[0], xy[1], c.ancho(), c.alto());
            Imgproc.rectangle(img, r, color(c.puerto(), f), Math.max(2, c.ancho() / 40));
            texto(img, String.format("P:%02d", c.puerto() + 1), new Rect(r.x, r.y + r.height / 6, r.width, r.height / 3), color(c.puerto(), f));
            texto(img, String.format("#%03d", c.indice() + 1), new Rect(r.x, r.y + r.height / 2, r.width, r.height / 3), color(c.puerto(), f));
        }
        return img;
    }

    /** PNG en memoria (para mostrarlo en JavaFX o guardarlo como evidencia). */
    public static byte[] png(Mat img) {
        MatOfByte buf = new MatOfByte();
        Imgcodecs.imencode(".png", img, buf);
        return buf.toArray();
    }

    private static Scalar gris(int g) {
        return new Scalar(g, g, g);
    }

    private static Scalar color(int puerto, double f) {
        Scalar c = COLOR_PUERTO[puerto % COLOR_PUERTO.length];
        return new Scalar(c.val[0] * f, c.val[1] * f, c.val[2] * f);
    }

    /** Escribe el texto centrado y lo mas grande posible dentro del rectangulo. */
    private static void texto(Mat img, String t, Rect r, Scalar color) {
        int fuente = Imgproc.FONT_HERSHEY_SIMPLEX;
        int grosor = Math.max(1, r.height / 10);
        int[] base = new int[1];
        Size s = Imgproc.getTextSize(t, fuente, 1.0, grosor, base);
        double escala = Math.min((r.width * 0.9) / s.width, (r.height * 0.7) / s.height);
        if (escala <= 0.05) {
            return;
        }
        Size s2 = Imgproc.getTextSize(t, fuente, escala, grosor, base);
        Point p = new Point(r.x + (r.width - s2.width) / 2, r.y + (r.height + s2.height) / 2);
        Imgproc.putText(img, t, p, fuente, escala, color, grosor, Imgproc.LINE_AA);
    }
}
