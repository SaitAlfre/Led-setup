package com.ejemplo.pantallasled.camara;

import org.opencv.core.Mat;
import org.opencv.videoio.VideoCapture;
import org.opencv.videoio.Videoio;

/**
 * Webcam conectada a la PC (USB o la de la laptop), sin internet. Se usa para la rafaga de fotos y para el modo
 * destello, donde la camara no se mueve entre una foto y otra.
 */
public final class SaDuJoErCamaraWeb implements AutoCloseable {

    private final VideoCapture captura;

    public SaDuJoErCamaraWeb(int saDuJoErIndice) {
        SaDuJoErOpenCvLocal.saDuJoErCargar();
        boolean saDuJoErWindows = System.getProperty("os.name", "").toLowerCase().contains("win");
        captura = saDuJoErWindows ? new VideoCapture(saDuJoErIndice, Videoio.CAP_DSHOW) : new VideoCapture(saDuJoErIndice);
        if (!captura.isOpened()) {
            throw new IllegalStateException("No se pudo abrir la cámara " + (saDuJoErIndice + 1)
                    + ". Revisa que esté conectada y que ninguna otra app la esté usando.");
        }
        captura.set(Videoio.CAP_PROP_FRAME_WIDTH, 1920);
        captura.set(Videoio.CAP_PROP_FRAME_HEIGHT, 1080);
        for (int saDuJoErI = 0; saDuJoErI < 5; saDuJoErI++) {
            captura.read(new Mat());    // la camara ajusta su exposicion en los primeros cuadros
        }
    }

    /** Una foto actual (descarta los cuadros que la camara tenia guardados). */
    public Mat saDuJoErFoto() {
        Mat saDuJoErM = new Mat();
        for (int saDuJoErI = 0; saDuJoErI < 3; saDuJoErI++) {
            captura.read(saDuJoErM);
        }
        if (saDuJoErM.empty()) {
            throw new IllegalStateException("La cámara no devolvió imagen.");
        }
        return saDuJoErM;
    }

    @Override
    public void close() {
        captura.release();
    }
}
