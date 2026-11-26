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
public class SaDuJoErNotificador {

    /** Zonas de aviso de cada ventana (principal y Modo completo); se usa la de la ventana con foco. */
    private final java.util.List<VBox> zonas = new java.util.ArrayList<>();

    public void saDuJoErRegistrar(VBox saDuJoErZona) {
        zonas.remove(saDuJoErZona);
        zonas.add(0, saDuJoErZona);
    }

    public void saDuJoErExito(String saDuJoErMensaje) {
        saDuJoErToast(saDuJoErMensaje, Feather.CHECK_CIRCLE, Styles.SUCCESS);
    }

    public void saDuJoErError(String saDuJoErMensaje) {
        saDuJoErToast(saDuJoErMensaje, Feather.ALERT_TRIANGLE, Styles.DANGER);
    }

    public void saDuJoErInfo(String saDuJoErMensaje) {
        saDuJoErToast(saDuJoErMensaje, Feather.INFO, Styles.ACCENT);
    }

    private VBox saDuJoErZona() {
        for (VBox saDuJoErZ : zonas) {
            if (saDuJoErZ.getScene() != null && saDuJoErZ.getScene().getWindow() != null && saDuJoErZ.getScene().getWindow().isFocused()) {
                return saDuJoErZ;
            }
        }
        for (VBox saDuJoErZ : zonas) {
            if (saDuJoErZ.getScene() != null && saDuJoErZ.getScene().getWindow() != null && saDuJoErZ.getScene().getWindow().isShowing()) {
                return saDuJoErZ;
            }
        }
        return zonas.isEmpty() ? null : zonas.get(0);
    }

    public boolean saDuJoErConfirmar(String saDuJoErTitulo, String saDuJoErMensaje) {
        VBox saDuJoErZona = saDuJoErZona();
        ButtonType saDuJoErCancelar = new ButtonType("Cancelar", ButtonBar.ButtonData.CANCEL_CLOSE);
        ButtonType saDuJoErSi = new ButtonType("Sí, continuar", ButtonBar.ButtonData.OK_DONE);
        Alert saDuJoErA = new Alert(Alert.AlertType.CONFIRMATION, saDuJoErMensaje, saDuJoErCancelar, saDuJoErSi);
        // Enter = Cancelar: una tecla por accidente nunca escribe en la tarjeta. Para seguir hay que pulsar
        // «Sí, continuar» a propósito (no evita un clic de mouse, por eso sigue la regla de no tocar el diálogo).
        if (saDuJoErA.getDialogPane().lookupButton(saDuJoErSi) instanceof Button saDuJoErB) {
            saDuJoErB.setDefaultButton(false);
        }
        if (saDuJoErA.getDialogPane().lookupButton(saDuJoErCancelar) instanceof Button saDuJoErB) {
            saDuJoErB.setDefaultButton(true);
        }
        saDuJoErA.setTitle(saDuJoErTitulo);
        saDuJoErA.setHeaderText(saDuJoErTitulo);
        if (saDuJoErZona != null && saDuJoErZona.getScene() != null) {
            saDuJoErA.initOwner(saDuJoErZona.getScene().getWindow());
        }
        return saDuJoErA.showAndWait().map(saDuJoErB -> saDuJoErB.getButtonData() == ButtonBar.ButtonData.OK_DONE).orElse(false);
    }

    private void saDuJoErToast(String saDuJoErMensaje, Ikon saDuJoErIcono, String saDuJoErEstilo) {
        VBox saDuJoErZona = saDuJoErZona();
        if (saDuJoErZona == null) {
            return;
        }
        Notification saDuJoErN = new Notification(saDuJoErMensaje, new FontIcon(saDuJoErIcono));
        saDuJoErN.getStyleClass().addAll(saDuJoErEstilo, Styles.ELEVATED_2);
        saDuJoErN.setPrefWidth(360);
        saDuJoErN.setMaxWidth(360);
        saDuJoErN.setOnClose(saDuJoErE -> saDuJoErZona.getChildren().remove(saDuJoErN));
        saDuJoErZona.getChildren().add(saDuJoErN);
        // Sin montones: a la vista solo los 2 avisos más nuevos.
        while (saDuJoErZona.getChildren().size() > 2) {
            saDuJoErZona.getChildren().remove(0);
        }
        Animations.fadeInUp(saDuJoErN, Duration.millis(250)).play();
        PauseTransition saDuJoErEspera = new PauseTransition(Duration.seconds(3.5));
        saDuJoErEspera.setOnFinished(saDuJoErE -> {
            var saDuJoErSalida = Animations.fadeOut(saDuJoErN, Duration.millis(250));
            saDuJoErSalida.setOnFinished(saDuJoErF -> saDuJoErZona.getChildren().remove(saDuJoErN));
            saDuJoErSalida.play();
        });
        saDuJoErEspera.play();
    }
}
