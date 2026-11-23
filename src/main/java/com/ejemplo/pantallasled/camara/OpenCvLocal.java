package com.ejemplo.pantallasled.camara;

/**
 * Carga OpenCV desde el propio .jar (la libreria nativa de Windows, Linux o macOS viene dentro).
 * No descarga nada: funciona sin internet.
 */
public final class OpenCvLocal {

    private static volatile boolean cargado;

    private OpenCvLocal() {
    }

    public static synchronized void cargar() {
        if (!cargado) {
            nu.pattern.OpenCV.loadLocally();
            cargado = true;
        }
    }
}
