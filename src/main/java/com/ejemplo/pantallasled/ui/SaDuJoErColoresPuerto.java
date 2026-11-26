package com.ejemplo.pantallasled.ui;

import javafx.scene.paint.Color;

/** Un color por puerto de la emisora (se repiten despues del 10). */
public final class SaDuJoErColoresPuerto {

    private static final String[] HEX = {
            "#2f9bff", "#3fb950", "#f0b429", "#d2a8ff", "#ff7b72",
            "#56d4dd", "#ff9f4a", "#a5d6ff", "#f778ba", "#b8e986"};

    private SaDuJoErColoresPuerto() {
    }

    /** @param puerto empieza en 1 */
    public static Color saDuJoErColor(int saDuJoErPuerto) {
        return Color.web(saDuJoErHex(saDuJoErPuerto));
    }

    public static String saDuJoErHex(int saDuJoErPuerto) {
        return HEX[(saDuJoErPuerto - 1) % HEX.length];
    }
}
