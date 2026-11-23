package com.ejemplo.pantallasled;

import javafx.application.Application;

/**
 * Punto de entrada. Se separa de {@link JavaFxApplication} para que la app arranque
 * con el classpath normal (sin modulos de Java) al ejecutar con Maven, el IDE o el .bat.
 */
public class Launcher {
    public static void main(String[] args) {
        Application.launch(JavaFxApplication.class, args);
    }
}
