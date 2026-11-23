package com.ejemplo.pantallasled.camara;

import com.ejemplo.pantallasled.tarjeta.InfoTarjeta;
import com.ejemplo.pantallasled.tarjeta.InfoTarjeta.PuertoDetectado;
import com.ejemplo.pantallasled.tarjeta.InfoTarjeta.ReceptoraDetectada;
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
final class FotoSimulada {

    private FotoSimulada() {
    }

    static InfoTarjeta info(int... receptorasPorPuerto) {
        List<PuertoDetectado> det = new ArrayList<>();
        for (int p = 0; p < receptorasPorPuerto.length; p++) {
            List<ReceptoraDetectada> rs = new ArrayList<>();
            for (int i = 0; i < receptorasPorPuerto[p]; i++) {
                rs.add(new ReceptoraDetectada(i, 0x4101, 128, 128, 0, 0));
            }
            det.add(new PuertoDetectado(p, rs.isEmpty() ? 0 : 128, rs.isEmpty() ? 0 : 128, 0, 0, rs));
        }
        return new InfoTarjeta("COM3", 1, "MCTRL300", receptorasPorPuerto.length, 512, null, 25.88, det);
    }

    /**
     * La pantalla real vista de frente: cada receptora (id de marca) en su celda fisica.
     *
     * @param celdaFisica id de marca → {columna, fila} reales
     * @param girados     ids de gabinetes montados girados 90°
     */
    static Mat pantallaFisica(Mat video, Map<Integer, Casilla> casillas, Map<Integer, int[]> celdaFisica,
                              List<Integer> girados) {
        int cols = celdaFisica.values().stream().mapToInt(c -> c[0]).max().orElse(0) + 1;
        int filas = celdaFisica.values().stream().mapToInt(c -> c[1]).max().orElse(0) + 1;
        Casilla una = casillas.values().iterator().next();
        int w = una.ancho();
        int h = una.alto();
        Mat fisica = new Mat(filas * h, cols * w, CvType.CV_8UC3, new Scalar(12, 12, 12));
        celdaFisica.forEach((id, c) -> {
            Casilla k = casillas.get(id);
            Mat pedazo = video.submat(new Rect(k.x(), k.y(), w, h)).clone();
            if (girados.contains(id)) {
                Core.rotate(pedazo, pedazo, Core.ROTATE_90_CLOCKWISE);
            }
            pedazo.copyTo(fisica.submat(new Rect(c[0] * w, c[1] * h, w, h)));
            // separacion oscura entre gabinetes
            Imgproc.rectangle(fisica, new Rect(c[0] * w, c[1] * h, w, h), new Scalar(25, 25, 25), 1);
        });
        return fisica;
    }

    /** Proyecta la pantalla en una foto: {@code destino} son las 4 esquinas (sup-izq, sup-der, inf-der, inf-izq). */
    static Mat proyectar(Mat fisica, Size foto, Point[] destino, Mat fondo) {
        MatOfPoint2f src = new MatOfPoint2f(new Point(0, 0), new Point(fisica.cols(), 0),
                new Point(fisica.cols(), fisica.rows()), new Point(0, fisica.rows()));
        Mat h = Imgproc.getPerspectiveTransform(src, new MatOfPoint2f(destino));
        Mat salida = fondo != null ? fondo : new Mat(foto, CvType.CV_8UC3, new Scalar(70, 80, 90));
        Mat mascara = new Mat(fisica.size(), CvType.CV_8UC1, new Scalar(255));
        Mat proyectada = new Mat();
        Mat mascaraP = new Mat();
        // una camara real promedia la luz de cada pixel del sensor: si la pantalla se achica mucho, se suaviza
        // antes (si no, el remuestreo inventa un moire que ninguna camara produce)
        double escala = Math.hypot(destino[1].x - destino[0].x, destino[1].y - destino[0].y) / fisica.cols();
        Mat fuente = fisica;
        if (escala < 0.7) {
            fuente = new Mat();
            Imgproc.GaussianBlur(fisica, fuente, new Size(0, 0), 0.45 / escala);
        }
        Imgproc.warpPerspective(fuente, proyectada, h, foto, Imgproc.INTER_AREA);
        Imgproc.warpPerspective(mascara, mascaraP, h, foto, Imgproc.INTER_NEAREST);
        proyectada.copyTo(salida, mascaraP);
        return salida;
    }

    /** Desenfoque y ruido de camara. */
    static Mat ensuciar(Mat foto, double desenfoque, double ruido, long semilla) {
        Mat r = foto.clone();
        if (desenfoque > 0) {
            Imgproc.GaussianBlur(r, r, new Size(0, 0), desenfoque);
        }
        if (ruido > 0) {
            Mat n = new Mat(r.size(), CvType.CV_16SC3);
            Core.setRNGSeed((int) semilla);
            Core.randn(n, 0, ruido);
            Mat r16 = new Mat();
            r.convertTo(r16, CvType.CV_16SC3);
            Core.add(r16, n, r16);
            r16.convertTo(r, CvType.CV_8UC3);
        }
        return r;
    }

    /** Reflejo de sol: una mancha blanca que satura parte de la foto. */
    static Mat reflejo(Mat foto, Point centro, Size ejes) {
        Mat capa = Mat.zeros(foto.size(), foto.type());
        Imgproc.ellipse(capa, centro, ejes, 20, 0, 360, new Scalar(255, 255, 255), -1);
        Imgproc.GaussianBlur(capa, capa, new Size(0, 0), Math.max(3, ejes.width / 6));
        Mat r = new Mat();
        Core.add(foto, capa, r);
        return r;
    }

    /**
     * Aspecto real de un LED: cada pixel es un punto de luz con espacio negro alrededor (se agranda 4 veces y
     * se apaga el borde de cada pixel). Asi se prueba que las marcas se leen aunque se vean "punteadas".
     */
    static Mat rejillaLed(Mat fisica) {
        int k = 4;
        Mat grande = new Mat();
        Imgproc.resize(fisica, grande, new Size(fisica.cols() * k, fisica.rows() * k), 0, 0, Imgproc.INTER_NEAREST);
        Mat mascara = new Mat(grande.size(), CvType.CV_8UC3, new Scalar(0, 0, 0));
        for (int y = 0; y < grande.rows(); y += k) {
            for (int x = 0; x < grande.cols(); x += k) {
                Imgproc.rectangle(mascara, new Rect(x + 1, y + 1, k - 2, k - 2), new Scalar(255, 255, 255), -1);
            }
        }
        Mat r = new Mat();
        Core.bitwise_and(grande, mascara, r);
        return r;
    }

    static Point[] rect(double x0, double y0, double x1, double y1) {
        return new Point[]{new Point(x0, y0), new Point(x1, y0), new Point(x1, y1), new Point(x0, y1)};
    }

    static Random azar(long s) {
        return new Random(s);
    }
}
