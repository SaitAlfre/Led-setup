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
public final class SaDuJoErDetectorMarcas {

    /**
     * Una marca encontrada.
     *
     * @param id       numero de la marca (identifica la receptora)
     * @param esquinas 4 esquinas en la foto, en el orden de la marca: arriba-izq, arriba-der, abajo-der, abajo-izq
     */
    public record SaDuJoErMarca(int id, Point[] esquinas) {

        public Point saDuJoErCentro() {
            double saDuJoErX = 0;
            double saDuJoErY = 0;
            for (Point saDuJoErP : esquinas) {
                saDuJoErX += saDuJoErP.x;
                saDuJoErY += saDuJoErP.y;
            }
            return new Point(saDuJoErX / 4, saDuJoErY / 4);
        }

        /** Lado más corto dividido por el más largo: 1 = cuadrado de frente; ~0,5 = visto a unos 60°. */
        public double saDuJoErProporcionLados() {
            double saDuJoErMin = Double.MAX_VALUE;
            double saDuJoErMax = 0;
            for (int saDuJoErI = 0; saDuJoErI < 4; saDuJoErI++) {
                Point saDuJoErA = esquinas[saDuJoErI];
                Point saDuJoErB = esquinas[(saDuJoErI + 1) % 4];
                double saDuJoErD = Math.hypot(saDuJoErA.x - saDuJoErB.x, saDuJoErA.y - saDuJoErB.y);
                saDuJoErMin = Math.min(saDuJoErMin, saDuJoErD);
                saDuJoErMax = Math.max(saDuJoErMax, saDuJoErD);
            }
            return saDuJoErMax == 0 ? 0 : saDuJoErMin / saDuJoErMax;
        }

        /** Largo medio del lado, en pixeles de la foto. */
        public double saDuJoErLado() {
            double saDuJoErS = 0;
            for (int saDuJoErI = 0; saDuJoErI < 4; saDuJoErI++) {
                Point saDuJoErA = esquinas[saDuJoErI];
                Point saDuJoErB = esquinas[(saDuJoErI + 1) % 4];
                saDuJoErS += Math.hypot(saDuJoErA.x - saDuJoErB.x, saDuJoErA.y - saDuJoErB.y);
            }
            return saDuJoErS / 4;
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

    private SaDuJoErDetectorMarcas() {
    }

    /** {@code false} para cuadriláteros muy deformados, que en las fotos reales fueron lecturas falsas. */
    public static boolean saDuJoErFormaPlausible(SaDuJoErMarca saDuJoErM) {
        return saDuJoErM.saDuJoErProporcionLados() >= PROPORCION_MINIMA;
    }

    public static Mat saDuJoErLeer(Path saDuJoErArchivo) {
        SaDuJoErOpenCvLocal.saDuJoErCargar();
        Mat saDuJoErImg = Imgcodecs.imread(saDuJoErArchivo.toAbsolutePath().toString(), Imgcodecs.IMREAD_COLOR);
        if (saDuJoErImg.empty()) {
            throw new IllegalArgumentException("No se pudo abrir la foto " + saDuJoErArchivo.getFileName()
                    + " (usa JPG o PNG).");
        }
        return saDuJoErImg;
    }

    /** Marcas de una foto (una por id). */
    public static List<SaDuJoErMarca> saDuJoErDetectar(Mat saDuJoErFoto) {
        SaDuJoErOpenCvLocal.saDuJoErCargar();
        Mat saDuJoErGris = new Mat();
        if (saDuJoErFoto.channels() == 1) {
            saDuJoErFoto.copyTo(saDuJoErGris);
        } else {
            Imgproc.cvtColor(saDuJoErFoto, saDuJoErGris, Imgproc.COLOR_BGR2GRAY);
        }
        // Fotos de celular muy grandes: se reducen (la marca sigue teniendo pixeles de sobra y es mas rapido)
        double saDuJoErEscala = 1;
        int saDuJoErLado = Math.max(saDuJoErGris.cols(), saDuJoErGris.rows());
        if (saDuJoErLado > 3200) {
            saDuJoErEscala = 3200.0 / saDuJoErLado;
            Imgproc.resize(saDuJoErGris, saDuJoErGris, new Size(saDuJoErGris.cols() * saDuJoErEscala, saDuJoErGris.rows() * saDuJoErEscala), 0, 0, Imgproc.INTER_AREA);
        }
        ArucoDetector saDuJoErDet = saDuJoErDetector();
        Map<Integer, SaDuJoErMarca> saDuJoErEncontradas = new LinkedHashMap<>();
        for (Mat saDuJoErVariante : saDuJoErVariantes(saDuJoErGris)) {
            List<Mat> saDuJoErEsquinas = new ArrayList<>();
            Mat saDuJoErIds = new Mat();
            saDuJoErDet.detectMarkers(saDuJoErVariante, saDuJoErEsquinas, saDuJoErIds);
            for (int saDuJoErI = 0; saDuJoErI < saDuJoErEsquinas.size(); saDuJoErI++) {
                int saDuJoErId = (int) saDuJoErIds.get(saDuJoErI, 0)[0];
                Point[] saDuJoErPs = new Point[4];
                for (int saDuJoErK = 0; saDuJoErK < 4; saDuJoErK++) {
                    double[] saDuJoErV = saDuJoErEsquinas.get(saDuJoErI).get(0, saDuJoErK);
                    saDuJoErPs[saDuJoErK] = new Point(saDuJoErV[0] / saDuJoErEscala, saDuJoErV[1] / saDuJoErEscala);
                }
                SaDuJoErMarca saDuJoErM = new SaDuJoErMarca(saDuJoErId, saDuJoErPs);
                SaDuJoErMarca saDuJoErAntes = saDuJoErEncontradas.get(saDuJoErId);
                if (saDuJoErAntes == null || saDuJoErM.saDuJoErLado() > saDuJoErAntes.saDuJoErLado()) {
                    saDuJoErEncontradas.put(saDuJoErId, saDuJoErM);
                }
            }
        }
        return List.copyOf(saDuJoErEncontradas.values());
    }

    /**
     * Rafaga: varias fotos desde el mismo lugar (por ejemplo la webcam con distintos niveles de gris en el
     * LED). Basta con que cada marca se vea bien en una de ellas.
     */
    public static List<SaDuJoErMarca> saDuJoErDetectarRafaga(Collection<Mat> saDuJoErFotos) {
        Map<Integer, SaDuJoErMarca> saDuJoErTodas = new LinkedHashMap<>();
        for (Mat saDuJoErF : saDuJoErFotos) {
            for (SaDuJoErMarca saDuJoErM : saDuJoErDetectar(saDuJoErF)) {
                SaDuJoErMarca saDuJoErAntes = saDuJoErTodas.get(saDuJoErM.id());
                if (saDuJoErAntes == null || saDuJoErM.saDuJoErLado() > saDuJoErAntes.saDuJoErLado()) {
                    saDuJoErTodas.put(saDuJoErM.id(), saDuJoErM);
                }
            }
        }
        return List.copyOf(saDuJoErTodas.values());
    }

    private static ArucoDetector saDuJoErDetector() {
        DetectorParameters saDuJoErP = new DetectorParameters();
        saDuJoErP.set_cornerRefinementMethod(Objdetect.CORNER_REFINE_SUBPIX);
        saDuJoErP.set_adaptiveThreshWinSizeMin(3);
        saDuJoErP.set_adaptiveThreshWinSizeMax(53);
        saDuJoErP.set_adaptiveThreshWinSizeStep(10);
        saDuJoErP.set_minMarkerPerimeterRate(0.01);
        return new ArucoDetector(SaDuJoErDibujoPatron.saDuJoErDiccionario(), saDuJoErP);
    }

    private static List<Mat> saDuJoErVariantes(Mat saDuJoErGris) {
        List<Mat> saDuJoErV = new ArrayList<>();
        saDuJoErV.add(saDuJoErGris);
        // Contraste local: ayuda cuando una parte de la foto tiene sol o sombra
        Mat saDuJoErEq = new Mat();
        CLAHE saDuJoErClahe = Imgproc.createCLAHE(3.0, new Size(8, 8));
        saDuJoErClahe.apply(saDuJoErGris, saDuJoErEq);
        saDuJoErV.add(saDuJoErEq);
        // Oscurecida (gamma): recupera marcas "quemadas" por brillo alto
        Mat saDuJoErOscura = new Mat();
        Mat saDuJoErTabla = new Mat(1, 256, org.opencv.core.CvType.CV_8U);
        byte[] saDuJoErT = new byte[256];
        for (int saDuJoErI = 0; saDuJoErI < 256; saDuJoErI++) {
            saDuJoErT[saDuJoErI] = (byte) Math.round(255 * Math.pow(saDuJoErI / 255.0, 2.2));
        }
        saDuJoErTabla.put(0, 0, saDuJoErT);
        org.opencv.core.Core.LUT(saDuJoErGris, saDuJoErTabla, saDuJoErOscura);
        saDuJoErV.add(saDuJoErOscura);
        return saDuJoErV;
    }
}
