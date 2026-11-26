package com.ejemplo.pantallasled.controller;

import com.ejemplo.pantallasled.tarjeta.SaDuJoErInfoTarjeta;
import com.ejemplo.pantallasled.ui.SaDuJoErEstadoSesion;
import com.ejemplo.pantallasled.ui.SaDuJoErNotificador;
import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.TextInputControl;
import javafx.scene.input.KeyEvent;
import javafx.scene.control.Label;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;


/**
 * Ventana principal: solo Conectar, Setear con foto y Setear a mano. El botón «Modo completo» se quitó el
 * 20/11/2026 a pedido del usuario (lo veía innecesario); main-view.fxml y sus pantallas siguen en el código.
 */
@Component
@RequiredArgsConstructor
public class SaDuJoErInicioController {

    private static final Logger LOG = LoggerFactory.getLogger(SaDuJoErInicioController.class);

    private final SaDuJoErNotificador notificador;
    private final SaDuJoErEstadoSesion estado;

    @FXML private ToggleButton btnConectar;
    @FXML private ToggleButton btnFoto;
    @FXML private ToggleButton btnRango;
    @FXML private Label lblTarjetaMenu;
    @FXML private Label lblRamMenu;
    @FXML private Node paneConectar;
    @FXML private Node paneFoto;
    @FXML private Node paneRango;
    @FXML private VBox zonaNotificaciones;
    @FXML private javafx.scene.layout.HBox boxSiguiente;

    @FXML
    public void initialize() {
        notificador.saDuJoErRegistrar(zonaNotificaciones);
        ToggleGroup saDuJoErGrupo = new ToggleGroup();
        btnConectar.setToggleGroup(saDuJoErGrupo);
        btnFoto.setToggleGroup(saDuJoErGrupo);
        btnRango.setToggleGroup(saDuJoErGrupo);
        // Siempre queda un botón marcado (no se puede "desmarcar" la sección actual).
        saDuJoErGrupo.selectedToggleProperty().addListener((saDuJoErO, saDuJoErAntes, saDuJoErAhora) -> {
            if (saDuJoErAhora == null && saDuJoErAntes != null) {
                saDuJoErAntes.setSelected(true);
            }
        });
        estado.saDuJoErSeccionProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErS) -> {
            if (saDuJoErS != null) {
                saDuJoErMostrar(saDuJoErS);
                saDuJoErTraerAlFrente();
            }
        });
        estado.saDuJoErTarjetaProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErT) -> saDuJoErActualizarTarjeta(saDuJoErT));
        saDuJoErActualizarTarjeta(estado.saDuJoErTarjetaProperty().get());
        lblRamMenu.visibleProperty().bind(estado.saDuJoErRamSinGuardarProperty());
        lblRamMenu.managedProperty().bind(estado.saDuJoErRamSinGuardarProperty());
        paneConectar.sceneProperty().addListener((saDuJoErO, saDuJoErAntes, saDuJoErAhora) -> {
            if (saDuJoErAhora != null) {
                saDuJoErAhora.addEventFilter(KeyEvent.KEY_PRESSED, this::saDuJoErTecla);
            }
        });
        saDuJoErMostrar("conectar");
    }

    /** Atajos de la ventana: B buscar, F5 actualizar (solo leen la tarjeta), F foto, M a mano. */
    private void saDuJoErTecla(KeyEvent saDuJoErE) {
        Scene saDuJoErEscena = paneConectar.getScene();
        if (saDuJoErEscena == null || saDuJoErE.isShortcutDown() || saDuJoErE.isAltDown()
                || saDuJoErEscena.getFocusOwner() instanceof TextInputControl) {
            return;
        }
        switch (saDuJoErE.getCode()) {
            case F5, B -> {
                saDuJoErMostrar("conectar");
                if (saDuJoErEscena.lookup("#btnBuscar") instanceof Button saDuJoErB && !saDuJoErB.isDisabled()) {
                    LOG.info("[Interfaz] Atajo {}: Buscar/Actualizar", saDuJoErE.getCode());
                    saDuJoErB.fire();
                }
            }
            case F -> { if (!btnFoto.isDisabled()) saDuJoErMostrar("foto"); }
            case M -> { if (!btnRango.isDisabled()) saDuJoErMostrar("rango"); }
            default -> { return; }
        }
        saDuJoErE.consume();
    }

    @FXML
    private void saDuJoErVerConectar() {
        saDuJoErMostrar("conectar");
    }

    @FXML
    private void saDuJoErVerFoto() {
        saDuJoErMostrar("foto");
    }

    @FXML
    private void saDuJoErVerRango() {
        saDuJoErMostrar("rango");
    }

    private void saDuJoErMostrar(String saDuJoErSeccion) {
        paneConectar.setVisible("conectar".equals(saDuJoErSeccion));
        paneFoto.setVisible("foto".equals(saDuJoErSeccion));
        paneRango.setVisible("rango".equals(saDuJoErSeccion));
        btnConectar.setSelected("conectar".equals(saDuJoErSeccion));
        btnFoto.setSelected("foto".equals(saDuJoErSeccion));
        btnRango.setSelected("rango".equals(saDuJoErSeccion));
        LOG.info("[Interfaz] Sección: {}", saDuJoErSeccion);
    }

    private void saDuJoErTraerAlFrente() {
        if (paneConectar.getScene() != null && paneConectar.getScene().getWindow() instanceof Stage saDuJoErS) {
            saDuJoErS.toFront();
        }
    }

    /** Sin tarjeta solo se puede Conectar; al encontrarla se habilitan los dos caminos. */
    private void saDuJoErActualizarTarjeta(SaDuJoErInfoTarjeta saDuJoErT) {
        boolean saDuJoErHay = saDuJoErT != null;
        btnFoto.setDisable(!saDuJoErHay);
        btnRango.setDisable(!saDuJoErHay);
        boxSiguiente.setVisible(saDuJoErHay);
        boxSiguiente.setManaged(saDuJoErHay);
        lblTarjetaMenu.setText(saDuJoErHay ? "●  " + saDuJoErT.nombre() : "○  Sin tarjeta");
        lblTarjetaMenu.getStyleClass().removeAll("menu-ok");
        if (saDuJoErHay) {
            lblTarjetaMenu.getStyleClass().add("menu-ok");
        } else if (!paneConectar.isVisible()) {
            saDuJoErMostrar("conectar");
        }
    }
}
