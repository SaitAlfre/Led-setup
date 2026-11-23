package com.ejemplo.pantallasled.ui;

import javafx.application.HostServices;
import org.springframework.stereotype.Component;

import java.io.File;

/** Abre un archivo exportado con el programa del sistema (navegador, visor de imagenes, Excel). */
@Component
public class AbridorArchivos {

    private HostServices hostServices;

    public void setHostServices(HostServices hostServices) {
        this.hostServices = hostServices;
    }

    public void abrir(File archivo) {
        if (hostServices != null) {
            hostServices.showDocument(archivo.toURI().toString());
        }
    }
}
