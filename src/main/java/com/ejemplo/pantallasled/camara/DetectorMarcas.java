package com.ejemplo.pantallasled.camara;

import org.opencv.core.Mat;
import org.opencv.core.Point;
import org.opencv.core.Size;
import org.opencv.imgcodecs.Imgcodecs;
import org.opencv.imgproc.CLAHE;
import org.opencv.imgproc.Imgproc;
import org.opencv.objdetect.ArucoDetector;
import org.opencv.objdetect.DetectorParameters;
import org.opencv.objdetect.Objdetect;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Busca las marcas ArUco en una foto. Es vision por computadora clasica (OpenCV), sin entrenamiento y sin
 * internet: tarda milisegundos y devuelve, por cada marca, su numero y sus 4 esquinas en la foto.
 * <p>
 * Para fotos dificiles (sol, reflejos, brillo alto) prueba varias versiones de la misma imagen (original,
 * contraste local y oscurecida) y junta lo que encontro en cada una.
 */
public final class DetectorMarcas {

    /**
     * Una marca encontrada.
     *
     * @param id       numero de la marca (identifica la receptora)
     * @param esquinas 4 esquinas en la foto, en el orden de la marca: arriba-izq, arriba-der, abajo-der, abajo-izq
     */
    public record Marca(int id, Point[] esquinas) {

        public Point centro() {
            double x = 0;
            double y = 0;
            for (Point p : esquinas) {
                x += p.x;
                y += p.y;
            }
            return new Point(x / 4, y / 4);
        }

        /** Lado más corto dividido por el más largo: 1 = cuadrado de frente; ~0,5 = visto a unos 60°. */
        public double proporcionLados() {
            double min = Double.MAX_VALUE;
            double max = 0;
            for (int i = 0; i < 4; i++) {
                Point a = esquinas[i];
                Point b = esquinas[(i + 1) % 4];
                double d = Math.hypot(a.x - b.x, a.y - b.y);
                min = Math.min(min, d);
                max = Math.max(max, d);
            }
            return max == 0 ? 0 : min / max;
        }

        /** Largo medio del lado, en pixeles de la foto. */
        public double lado() {
            double s = 0;
            for (int i = 0; i < 4; i++) {
                Point a = esquinas[i];
                Point b = esquinas[(i + 1) % 4];
                s += Math.hypot(a.x - b.x, a.y - b.y);
            }
            return s / 4;
        }
    }

    /**
     * Proporción mínima entre el lado más corto y el más largo para aceptar una marca.
     * <p>
     * Evidencia (fotos reales): las falsas de las Pruebas 4, 5 y 8 midieron 0,12–0,27 (ids 22, 167, 190, 109, 128)
     * y además eran diminutas (ver {@link AnalizadorFotos#filtrar}). En la Prueba 8 hubo marcas REALES vistas muy de
     * costado con 0,35 y 0,39 (P:01 #002 y #003), que con el mínimo anterior de 0,45 se perdían.
     */
    public static final double PROPORCION_MINIMA = 0.30;

    private DetectorMarcas() {
    }

    /** {@code false} para cuadriláteros muy deformados, que en las fotos reales fueron lecturas falsas. */
    public static boolean formaPlausible(Marca m) {
        return m.proporcionLados() >= PROPORCION_MINIMA;
    }

    public static Mat leer(Path archivo) {
        OpenCvLocal.cargar();
        Mat img = Imgcodecs.imread(archivo.toAbsolutePath().toString(), Imgcodecs.IMREAD_COLOR);
        if (img.empty()) {
            throw new IllegalArgumentException("No se pudo abrir la foto " + archivo.getFileName()
                    + " (usa JPG o PNG).");
        }
        return img;
    }

    /** Marcas de una foto (una por id). */
    public static List<Marca> detectar(Mat foto) {
        OpenCvLocal.cargar();
        Mat gris = new Mat();
        if (foto.channels() == 1) {
            foto.copyTo(gris);
        } else {
            Imgproc.cvtColor(foto, gris, Imgproc.COLOR_BGR2GRAY);
        }
        // Fotos de celular muy grandes: se reducen (la marca sigue teniendo pixeles de sobra y es mas rapido)
        double escala = 1;
        int lado = Math.max(gris.cols(), gris.rows());
        if (lado > 3200) {
            escala = 3200.0 / lado;
            Imgproc.resize(gris, gris, new Size(gris.cols() * escala, gris.rows() * escala), 0, 0, Imgproc.INTER_AREA);
        }
        ArucoDetector det = detector();
        Map<Integer, Marca> encontradas = new LinkedHashMap<>();
        for (Mat variante : variantes(gris)) {
            List<Mat> esquinas = new ArrayList<>();
            Mat ids = new Mat();
            det.detectMarkers(variante, esquinas, ids);
            for (int i = 0; i < esquinas.size(); i++) {
                int id = (int) ids.get(i, 0)[0];
                Point[] ps = new Point[4];
                for (int k = 0; k < 4; k++) {
                    double[] v = esquinas.get(i).get(0, k);
                    ps[k] = new Point(v[0] / escala, v[1] / escala);
                }
                Marca m = new Marca(id, ps);
                Marca antes = encontradas.get(id);
                if (antes == null || m.lado() > antes.lado()) {
                    encontradas.put(id, m);
                }
            }
        }
        return List.copyOf(encontradas.values());
    }

    /**
     * Rafaga: varias fotos desde el mismo lugar (por ejemplo la webcam con distintos niveles de gris en el
     * LED). Basta con que cada marca se vea bien en una de ellas.
     */
    public static List<Marca> detectarRafaga(Collection<Mat> fotos) {
        Map<Integer, Marca> todas = new LinkedHashMap<>();
        for (Mat f : fotos) {
            for (Marca m : detectar(f)) {
                Marca antes = todas.get(m.id());
                if (antes == null || m.lado() > antes.lado()) {
                    todas.put(m.id(), m);
                }
            }
        }
        return List.copyOf(todas.values());
    }

    private static ArucoDetector detector() {
        DetectorParameters p = new DetectorParameters();
        p.set_cornerRefinementMethod(Objdetect.CORNER_REFINE_SUBPIX);
        p.set_adaptiveThreshWinSizeMin(3);
        p.set_adaptiveThreshWinSizeMax(53);
        p.set_adaptiveThreshWinSizeStep(10);
        p.set_minMarkerPerimeterRate(0.01);
        return new ArucoDetector(DibujoPatron.diccionario(), p);
    }

    private static List<Mat> variantes(Mat gris) {
        List<Mat> v = new ArrayList<>();
        v.add(gris);
        // Contraste local: ayuda cuando una parte de la foto tiene sol o sombra
        Mat eq = new Mat();
        CLAHE clahe = Imgproc.createCLAHE(3.0, new Size(8, 8));
        clahe.apply(gris, eq);
        v.add(eq);
        // Oscurecida (gamma): recupera marcas "quemadas" por brillo alto
        Mat oscura = new Mat();
        Mat tabla = new Mat(1, 256, org.opencv.core.CvType.CV_8U);
        byte[] t = new byte[256];
        for (int i = 0; i < 256; i++) {
            t[i] = (byte) Math.round(255 * Math.pow(i / 255.0, 2.2));
        }
        tabla.put(0, 0, t);
        org.opencv.core.Core.LUT(gris, tabla, oscura);
        v.add(oscura);
        return v;
    }
}
