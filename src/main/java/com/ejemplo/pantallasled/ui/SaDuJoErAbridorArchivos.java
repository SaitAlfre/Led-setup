package com.ejemplo.pantallasled.ui;

import javafx.application.HostServices;
import org.springframework.stereotype.Component;

import java.io.File;

/** Abre un archivo exportado con el programa del sistema (navegador, visor de imagenes, Excel). */
@Component
public class SaDuJoErAbridorArchivos {

    private HostServices hostServices;

    public void saDuJoErSetHostServices(HostServices saDuJoErHostServices) {
        this.hostServices = saDuJoErHostServices;
    }

    public void saDuJoErAbrir(File saDuJoErArchivo) {
        if (hostServices != null) {
            hostServices.showDocument(saDuJoErArchivo.toURI().toString());
        }
    }
}
