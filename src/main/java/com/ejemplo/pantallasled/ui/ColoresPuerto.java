package com.ejemplo.pantallasled.ui;

import javafx.scene.paint.Color;

/** Un color por puerto de la emisora (se repiten despues del 10). */
public final class ColoresPuerto {

    private static final String[] HEX = {
            "#2f9bff", "#3fb950", "#f0b429", "#d2a8ff", "#ff7b72",
            "#56d4dd", "#ff9f4a", "#a5d6ff", "#f778ba", "#b8e986"};

    private ColoresPuerto() {
    }

    /** @param puerto empieza en 1 */
    public static Color color(int puerto) {
        return Color.web(hex(puerto));
    }

    public static String hex(int puerto) {
        return HEX[(puerto - 1) % HEX.length];
    }
}
