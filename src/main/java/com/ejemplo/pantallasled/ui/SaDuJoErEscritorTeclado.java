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
public class SaDuJoErEscritorTeclado {

    private final Timeline secuencia = new Timeline();

    public void saDuJoErEscribir(List<String> saDuJoErValores, Runnable saDuJoErAlTerminar) {
        Robot saDuJoErRobot = new Robot();
        List<Runnable> saDuJoErAcciones = new ArrayList<>();
        for (String saDuJoErV : saDuJoErValores) {
            // Ctrl+A para reemplazar lo que tenga el campo
            saDuJoErAcciones.add(() -> saDuJoErRobot.keyPress(KeyCode.CONTROL));
            saDuJoErAcciones.add(() -> saDuJoErRobot.keyType(KeyCode.A));
            saDuJoErAcciones.add(() -> saDuJoErRobot.keyRelease(KeyCode.CONTROL));
            for (char saDuJoErC : saDuJoErV.toCharArray()) {
                KeyCode saDuJoErK = saDuJoErTecla(saDuJoErC);
                if (saDuJoErK != null) {
                    saDuJoErAcciones.add(() -> saDuJoErRobot.keyType(saDuJoErK));
                }
            }
            saDuJoErAcciones.add(() -> saDuJoErRobot.keyType(KeyCode.TAB));
        }
        secuencia.stop();
        secuencia.getKeyFrames().clear();
        for (int saDuJoErI = 0; saDuJoErI < saDuJoErAcciones.size(); saDuJoErI++) {
            Runnable saDuJoErA = saDuJoErAcciones.get(saDuJoErI);
            secuencia.getKeyFrames().add(new KeyFrame(Duration.millis(60L * (saDuJoErI + 1)), saDuJoErE -> saDuJoErA.run()));
        }
        secuencia.setOnFinished(saDuJoErE -> saDuJoErAlTerminar.run());
        secuencia.playFromStart();
    }

    static KeyCode saDuJoErTecla(char saDuJoErC) {
        if (saDuJoErC >= '0' && saDuJoErC <= '9') {
            return KeyCode.valueOf("DIGIT" + saDuJoErC);
        }
        return switch (saDuJoErC) {
            case '.' -> KeyCode.PERIOD;
            case ',' -> KeyCode.COMMA;
            case '-' -> KeyCode.MINUS;
            default -> null;
        };
    }
}
