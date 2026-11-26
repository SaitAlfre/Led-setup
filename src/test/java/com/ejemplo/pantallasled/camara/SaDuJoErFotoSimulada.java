package com.ejemplo.pantallasled.camara;

import com.ejemplo.pantallasled.tarjeta.SaDuJoErInfoTarjeta;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErInfoTarjeta.SaDuJoErPuertoDetectado;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErInfoTarjeta.SaDuJoErReceptoraDetectada;
import org.opencv.core.Core;
import org.opencv.core.CvType;
import org.opencv.core.Mat;
import org.opencv.core.MatOfPoint2f;
import org.opencv.core.Point;
import org.opencv.core.Rect;
import org.opencv.core.Scalar;
import org.opencv.core.Size;
import org.opencv.imgproc.Imgproc;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Genera "fotos" de una pantalla LED armada de cierta forma, para probar la deteccion sin camara ni hardware:
 * se toma el video de numeracion, se recorta el pedazo de cada receptora, se pega donde esta FISICAMENTE el
 * gabinete y luego se proyecta con perspectiva, desenfoque, ruido y reflejos como en una foto real.
 */
final class SaDuJoErFotoSimulada {

    private SaDuJoErFotoSimulada() {
    }

    static SaDuJoErInfoTarjeta saDuJoErInfo(int... saDuJoErReceptorasPorPuerto) {
        List<SaDuJoErPuertoDetectado> saDuJoErDet = new ArrayList<>();
        for (int saDuJoErP = 0; saDuJoErP < saDuJoErReceptorasPorPuerto.length; saDuJoErP++) {
            List<SaDuJoErReceptoraDetectada> saDuJoErRs = new ArrayList<>();
            for (int saDuJoErI = 0; saDuJoErI < saDuJoErReceptorasPorPuerto[saDuJoErP]; saDuJoErI++) {
                saDuJoErRs.add(new SaDuJoErReceptoraDetectada(saDuJoErI, 0x4101, 128, 128, 0, 0));
            }
            saDuJoErDet.add(new SaDuJoErPuertoDetectado(saDuJoErP, saDuJoErRs.isEmpty() ? 0 : 128, saDuJoErRs.isEmpty() ? 0 : 128, 0, 0, saDuJoErRs));
        }
        return new SaDuJoErInfoTarjeta("COM3", 1, "MCTRL300", saDuJoErReceptorasPorPuerto.length, 512, null, 25.88, saDuJoErDet);
    }

    /**
     * La pantalla real vista de frente: cada receptora (id de marca) en su celda fisica.
     *
     * @param celdaFisica id de marca → {columna, fila} reales
     * @param girados     ids de gabinetes montados girados 90°
     */
    static Mat saDuJoErPantallaFisica(Mat saDuJoErVideo, Map<Integer, SaDuJoErCasilla> saDuJoErCasillas, Map<Integer, int[]> saDuJoErCeldaFisica,
                              List<Integer> saDuJoErGirados) {
        int saDuJoErCols = saDuJoErCeldaFisica.values().stream().mapToInt(saDuJoErC -> saDuJoErC[0]).max().orElse(0) + 1;
        int saDuJoErFilas = saDuJoErCeldaFisica.values().stream().mapToInt(saDuJoErC -> saDuJoErC[1]).max().orElse(0) + 1;
        SaDuJoErCasilla saDuJoErUna = saDuJoErCasillas.values().iterator().next();
        int saDuJoErW = saDuJoErUna.ancho();
        int saDuJoErH = saDuJoErUna.alto();
        Mat saDuJoErFisica = new Mat(saDuJoErFilas * saDuJoErH, saDuJoErCols * saDuJoErW, CvType.CV_8UC3, new Scalar(12, 12, 12));
        saDuJoErCeldaFisica.forEach((saDuJoErId, saDuJoErC) -> {
            SaDuJoErCasilla saDuJoErK = saDuJoErCasillas.get(saDuJoErId);
            Mat saDuJoErPedazo = saDuJoErVideo.submat(new Rect(saDuJoErK.x(), saDuJoErK.y(), saDuJoErW, saDuJoErH)).clone();
            if (saDuJoErGirados.contains(saDuJoErId)) {
                Core.rotate(saDuJoErPedazo, saDuJoErPedazo, Core.ROTATE_90_CLOCKWISE);
            }
            saDuJoErPedazo.copyTo(saDuJoErFisica.submat(new Rect(saDuJoErC[0] * saDuJoErW, saDuJoErC[1] * saDuJoErH, saDuJoErW, saDuJoErH)));
            // separacion oscura entre gabinetes
            Imgproc.rectangle(saDuJoErFisica, new Rect(saDuJoErC[0] * saDuJoErW, saDuJoErC[1] * saDuJoErH, saDuJoErW, saDuJoErH), new Scalar(25, 25, 25), 1);
        });
        return saDuJoErFisica;
    }

    /** Proyecta la pantalla en una foto: {@code destino} son las 4 esquinas (sup-izq, sup-der, inf-der, inf-izq). */
    static Mat saDuJoErProyectar(Mat saDuJoErFisica, Size saDuJoErFoto, Point[] saDuJoErDestino, Mat saDuJoErFondo) {
        MatOfPoint2f saDuJoErSrc = new MatOfPoint2f(new Point(0, 0), new Point(saDuJoErFisica.cols(), 0),
                new Point(saDuJoErFisica.cols(), saDuJoErFisica.rows()), new Point(0, saDuJoErFisica.rows()));
        Mat saDuJoErH = Imgproc.getPerspectiveTransform(saDuJoErSrc, new MatOfPoint2f(saDuJoErDestino));
        Mat saDuJoErSalida = saDuJoErFondo != null ? saDuJoErFondo : new Mat(saDuJoErFoto, CvType.CV_8UC3, new Scalar(70, 80, 90));
        Mat saDuJoErMascara = new Mat(saDuJoErFisica.size(), CvType.CV_8UC1, new Scalar(255));
        Mat saDuJoErProyectada = new Mat();
        Mat saDuJoErMascaraP = new Mat();
        // una camara real promedia la luz de cada pixel del sensor: si la pantalla se achica mucho, se suaviza
        // antes (si no, el remuestreo inventa un moire que ninguna camara produce)
        double saDuJoErEscala = Math.hypot(saDuJoErDestino[1].x - saDuJoErDestino[0].x, saDuJoErDestino[1].y - saDuJoErDestino[0].y) / saDuJoErFisica.cols();
        Mat saDuJoErFuente = saDuJoErFisica;
        if (saDuJoErEscala < 0.7) {
            saDuJoErFuente = new Mat();
            Imgproc.GaussianBlur(saDuJoErFisica, saDuJoErFuente, new Size(0, 0), 0.45 / saDuJoErEscala);
        }
        Imgproc.warpPerspective(saDuJoErFuente, saDuJoErProyectada, saDuJoErH, saDuJoErFoto, Imgproc.INTER_AREA);
        Imgproc.warpPerspective(saDuJoErMascara, saDuJoErMascaraP, saDuJoErH, saDuJoErFoto, Imgproc.INTER_NEAREST);
        saDuJoErProyectada.copyTo(saDuJoErSalida, saDuJoErMascaraP);
        return saDuJoErSalida;
    }

    /** Desenfoque y ruido de camara. */
    static Mat saDuJoErEnsuciar(Mat saDuJoErFoto, double saDuJoErDesenfoque, double saDuJoErRuido, long saDuJoErSemilla) {
        Mat saDuJoErR = saDuJoErFoto.clone();
        if (saDuJoErDesenfoque > 0) {
            Imgproc.GaussianBlur(saDuJoErR, saDuJoErR, new Size(0, 0), saDuJoErDesenfoque);
        }
        if (saDuJoErRuido > 0) {
            Mat saDuJoErN = new Mat(saDuJoErR.size(), CvType.CV_16SC3);
            Core.setRNGSeed((int) saDuJoErSemilla);
            Core.randn(saDuJoErN, 0, saDuJoErRuido);
            Mat saDuJoErR16 = new Mat();
            saDuJoErR.convertTo(saDuJoErR16, CvType.CV_16SC3);
            Core.add(saDuJoErR16, saDuJoErN, saDuJoErR16);
            saDuJoErR16.convertTo(saDuJoErR, CvType.CV_8UC3);
        }
        return saDuJoErR;
    }

    /** Reflejo de sol: una mancha blanca que satura parte de la foto. */
    static Mat saDuJoErReflejo(Mat saDuJoErFoto, Point saDuJoErCentro, Size saDuJoErEjes) {
        Mat saDuJoErCapa = Mat.zeros(saDuJoErFoto.size(), saDuJoErFoto.type());
        Imgproc.ellipse(saDuJoErCapa, saDuJoErCentro, saDuJoErEjes, 20, 0, 360, new Scalar(255, 255, 255), -1);
        Imgproc.GaussianBlur(saDuJoErCapa, saDuJoErCapa, new Size(0, 0), Math.max(3, saDuJoErEjes.width / 6));
        Mat saDuJoErR = new Mat();
        Core.add(saDuJoErFoto, saDuJoErCapa, saDuJoErR);
        return saDuJoErR;
    }

    /**
     * Aspecto real de un LED: cada pixel es un punto de luz con espacio negro alrededor (se agranda 4 veces y
     * se apaga el borde de cada pixel). Asi se prueba que las marcas se leen aunque se vean "punteadas".
     */
    static Mat saDuJoErRejillaLed(Mat saDuJoErFisica) {
        int saDuJoErK = 4;
        Mat saDuJoErGrande = new Mat();
        Imgproc.resize(saDuJoErFisica, saDuJoErGrande, new Size(saDuJoErFisica.cols() * saDuJoErK, saDuJoErFisica.rows() * saDuJoErK), 0, 0, Imgproc.INTER_NEAREST);
        Mat saDuJoErMascara = new Mat(saDuJoErGrande.size(), CvType.CV_8UC3, new Scalar(0, 0, 0));
        for (int saDuJoErY = 0; saDuJoErY < saDuJoErGrande.rows(); saDuJoErY += saDuJoErK) {
            for (int saDuJoErX = 0; saDuJoErX < saDuJoErGrande.cols(); saDuJoErX += saDuJoErK) {
                Imgproc.rectangle(saDuJoErMascara, new Rect(saDuJoErX + 1, saDuJoErY + 1, saDuJoErK - 2, saDuJoErK - 2), new Scalar(255, 255, 255), -1);
            }
        }
        Mat saDuJoErR = new Mat();
        Core.bitwise_and(saDuJoErGrande, saDuJoErMascara, saDuJoErR);
        return saDuJoErR;
    }

    static Point[] saDuJoErRect(double saDuJoErX0, double saDuJoErY0, double saDuJoErX1, double saDuJoErY1) {
        return new Point[]{new Point(saDuJoErX0, saDuJoErY0), new Point(saDuJoErX1, saDuJoErY0), new Point(saDuJoErX1, saDuJoErY1), new Point(saDuJoErX0, saDuJoErY1)};
    }

    static Random saDuJoErAzar(long saDuJoErS) {
        return new Random(saDuJoErS);
    }
}
