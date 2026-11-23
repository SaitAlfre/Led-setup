package com.ejemplo.pantallasled.ui;

import atlantafx.base.controls.Notification;
import atlantafx.base.theme.Styles;
import atlantafx.base.util.Animations;
import javafx.animation.PauseTransition;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.layout.VBox;
import javafx.util.Duration;
import org.kordamp.ikonli.Ikon;
import org.kordamp.ikonli.feather.Feather;
import org.kordamp.ikonli.javafx.FontIcon;
import org.springframework.stereotype.Component;

/** Avisos flotantes (abajo a la derecha) y dialogo de confirmacion. */
@Component
public class Notificador {

    /** Zonas de aviso de cada ventana (principal y Modo completo); se usa la de la ventana con foco. */
    private final java.util.List<VBox> zonas = new java.util.ArrayList<>();

    public void registrar(VBox zona) {
        zonas.remove(zona);
        zonas.add(0, zona);
    }

    public void exito(String mensaje) {
        toast(mensaje, Feather.CHECK_CIRCLE, Styles.SUCCESS);
    }

    public void error(String mensaje) {
        toast(mensaje, Feather.ALERT_TRIANGLE, Styles.DANGER);
    }

    public void info(String mensaje) {
        toast(mensaje, Feather.INFO, Styles.ACCENT);
    }

    private VBox zona() {
        for (VBox z : zonas) {
            if (z.getScene() != null && z.getScene().getWindow() != null && z.getScene().getWindow().isFocused()) {
                return z;
            }
        }
        for (VBox z : zonas) {
            if (z.getScene() != null && z.getScene().getWindow() != null && z.getScene().getWindow().isShowing()) {
                return z;
            }
        }
        return zonas.isEmpty() ? null : zonas.get(0);
    }

    public boolean confirmar(String titulo, String mensaje) {
        VBox zona = zona();
        ButtonType cancelar = new ButtonType("Cancelar", ButtonBar.ButtonData.CANCEL_CLOSE);
        ButtonType si = new ButtonType("Sí, continuar", ButtonBar.ButtonData.OK_DONE);
        Alert a = new Alert(Alert.AlertType.CONFIRMATION, mensaje, cancelar, si);
        // Enter = Cancelar: una tecla por accidente nunca escribe en la tarjeta. Para seguir hay que pulsar
        // «Sí, continuar» a propósito (no evita un clic de mouse, por eso sigue la regla de no tocar el diálogo).
        if (a.getDialogPane().lookupButton(si) instanceof Button b) {
            b.setDefaultButton(false);
        }
        if (a.getDialogPane().lookupButton(cancelar) instanceof Button b) {
            b.setDefaultButton(true);
        }
        a.setTitle(titulo);
        a.setHeaderText(titulo);
        if (zona != null && zona.getScene() != null) {
            a.initOwner(zona.getScene().getWindow());
        }
        return a.showAndWait().map(b -> b.getButtonData() == ButtonBar.ButtonData.OK_DONE).orElse(false);
    }

    private void toast(String mensaje, Ikon icono, String estilo) {
        VBox zona = zona();
        if (zona == null) {
            return;
        }
        Notification n = new Notification(mensaje, new FontIcon(icono));
        n.getStyleClass().addAll(estilo, Styles.ELEVATED_2);
        n.setPrefWidth(360);
        n.setMaxWidth(360);
        n.setOnClose(e -> zona.getChildren().remove(n));
        zona.getChildren().add(n);
        // Sin montones: a la vista solo los 2 avisos más nuevos.
        while (zona.getChildren().size() > 2) {
            zona.getChildren().remove(0);
        }
        Animations.fadeInUp(n, Duration.millis(250)).play();
        PauseTransition espera = new PauseTransition(Duration.seconds(3.5));
        espera.setOnFinished(e -> {
            var salida = Animations.fadeOut(n, Duration.millis(250));
            salida.setOnFinished(f -> zona.getChildren().remove(n));
            salida.play();
        });
        espera.play();
    }
}
