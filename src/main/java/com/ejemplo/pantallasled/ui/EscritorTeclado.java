package com.ejemplo.pantallasled.ui;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.scene.input.KeyCode;
import javafx.scene.robot.Robot;
import javafx.util.Duration;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * "Robot" experimental: escribe valores en el programa que tenga el foco (NovaLCT),
 * como si fuera el teclado: selecciona el campo, escribe el numero y pasa al siguiente con Tab.
 * No conoce la pantalla de NovaLCT: el tecnico hace clic en el primer campo y el robot hace el resto.
 */
@Component
public class EscritorTeclado {

    private final Timeline secuencia = new Timeline();

    public void escribir(List<String> valores, Runnable alTerminar) {
        Robot robot = new Robot();
        List<Runnable> acciones = new ArrayList<>();
        for (String v : valores) {
            // Ctrl+A para reemplazar lo que tenga el campo
            acciones.add(() -> robot.keyPress(KeyCode.CONTROL));
            acciones.add(() -> robot.keyType(KeyCode.A));
            acciones.add(() -> robot.keyRelease(KeyCode.CONTROL));
            for (char c : v.toCharArray()) {
                KeyCode k = tecla(c);
                if (k != null) {
                    acciones.add(() -> robot.keyType(k));
                }
            }
            acciones.add(() -> robot.keyType(KeyCode.TAB));
        }
        secuencia.stop();
        secuencia.getKeyFrames().clear();
        for (int i = 0; i < acciones.size(); i++) {
            Runnable a = acciones.get(i);
            secuencia.getKeyFrames().add(new KeyFrame(Duration.millis(60L * (i + 1)), e -> a.run()));
        }
        secuencia.setOnFinished(e -> alTerminar.run());
        secuencia.playFromStart();
    }

    static KeyCode tecla(char c) {
        if (c >= '0' && c <= '9') {
            return KeyCode.valueOf("DIGIT" + c);
        }
        return switch (c) {
            case '.' -> KeyCode.PERIOD;
            case ',' -> KeyCode.COMMA;
            case '-' -> KeyCode.MINUS;
            default -> null;
        };
    }
}
