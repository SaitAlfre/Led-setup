package com.ejemplo.pantallasled.camara;

import org.opencv.core.Mat;
import org.opencv.videoio.VideoCapture;
import org.opencv.videoio.Videoio;

/**
 * Webcam conectada a la PC (USB o la de la laptop), sin internet. Se usa para la rafaga de fotos y para el modo
 * destello, donde la camara no se mueve entre una foto y otra.
 */
public final class CamaraWeb implements AutoCloseable {

    private final VideoCapture captura;

    public CamaraWeb(int indice) {
        OpenCvLocal.cargar();
        boolean windows = System.getProperty("os.name", "").toLowerCase().contains("win");
        captura = windows ? new VideoCapture(indice, Videoio.CAP_DSHOW) : new VideoCapture(indice);
        if (!captura.isOpened()) {
            throw new IllegalStateException("No se pudo abrir la cámara " + (indice + 1)
                    + ". Revisa que esté conectada y que ninguna otra app la esté usando.");
        }
        captura.set(Videoio.CAP_PROP_FRAME_WIDTH, 1920);
        captura.set(Videoio.CAP_PROP_FRAME_HEIGHT, 1080);
        for (int i = 0; i < 5; i++) {
            captura.read(new Mat());    // la camara ajusta su exposicion en los primeros cuadros
        }
    }

    /** Una foto actual (descarta los cuadros que la camara tenia guardados). */
    public Mat foto() {
        Mat m = new Mat();
        for (int i = 0; i < 3; i++) {
            captura.read(m);
        }
        if (m.empty()) {
            throw new IllegalStateException("La cámara no devolvió imagen.");
        }
        return m;
    }

    @Override
    public void close() {
        captura.release();
    }
}
