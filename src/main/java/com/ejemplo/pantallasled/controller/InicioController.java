package com.ejemplo.pantallasled.controller;

import com.ejemplo.pantallasled.tarjeta.InfoTarjeta;
import com.ejemplo.pantallasled.ui.EstadoSesion;
import com.ejemplo.pantallasled.ui.Notificador;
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
public class InicioController {

    private static final Logger LOG = LoggerFactory.getLogger(InicioController.class);

    private final Notificador notificador;
    private final EstadoSesion estado;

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
        notificador.registrar(zonaNotificaciones);
        ToggleGroup grupo = new ToggleGroup();
        btnConectar.setToggleGroup(grupo);
        btnFoto.setToggleGroup(grupo);
        btnRango.setToggleGroup(grupo);
        // Siempre queda un botón marcado (no se puede "desmarcar" la sección actual).
        grupo.selectedToggleProperty().addListener((o, antes, ahora) -> {
            if (ahora == null && antes != null) {
                antes.setSelected(true);
            }
        });
        estado.seccionProperty().addListener((o, a, s) -> {
            if (s != null) {
                mostrar(s);
                traerAlFrente();
            }
        });
        estado.tarjetaProperty().addListener((o, a, t) -> actualizarTarjeta(t));
        actualizarTarjeta(estado.tarjetaProperty().get());
        lblRamMenu.visibleProperty().bind(estado.ramSinGuardarProperty());
        lblRamMenu.managedProperty().bind(estado.ramSinGuardarProperty());
        paneConectar.sceneProperty().addListener((o, antes, ahora) -> {
            if (ahora != null) {
                ahora.addEventFilter(KeyEvent.KEY_PRESSED, this::tecla);
            }
        });
        mostrar("conectar");
    }

    /** Atajos de la ventana: B buscar, F5 actualizar (solo leen la tarjeta), F foto, M a mano. */
    private void tecla(KeyEvent e) {
        Scene escena = paneConectar.getScene();
        if (escena == null || e.isShortcutDown() || e.isAltDown()
                || escena.getFocusOwner() instanceof TextInputControl) {
            return;
        }
        switch (e.getCode()) {
            case F5, B -> {
                mostrar("conectar");
                if (escena.lookup("#btnBuscar") instanceof Button b && !b.isDisabled()) {
                    LOG.info("[Interfaz] Atajo {}: Buscar/Actualizar", e.getCode());
                    b.fire();
                }
            }
            case F -> { if (!btnFoto.isDisabled()) mostrar("foto"); }
            case M -> { if (!btnRango.isDisabled()) mostrar("rango"); }
            default -> { return; }
        }
        e.consume();
    }

    @FXML
    private void verConectar() {
        mostrar("conectar");
    }

    @FXML
    private void verFoto() {
        mostrar("foto");
    }

    @FXML
    private void verRango() {
        mostrar("rango");
    }

    private void mostrar(String seccion) {
        paneConectar.setVisible("conectar".equals(seccion));
        paneFoto.setVisible("foto".equals(seccion));
        paneRango.setVisible("rango".equals(seccion));
        btnConectar.setSelected("conectar".equals(seccion));
        btnFoto.setSelected("foto".equals(seccion));
        btnRango.setSelected("rango".equals(seccion));
        LOG.info("[Interfaz] Sección: {}", seccion);
    }

    private void traerAlFrente() {
        if (paneConectar.getScene() != null && paneConectar.getScene().getWindow() instanceof Stage s) {
            s.toFront();
        }
    }

    /** Sin tarjeta solo se puede Conectar; al encontrarla se habilitan los dos caminos. */
    private void actualizarTarjeta(InfoTarjeta t) {
        boolean hay = t != null;
        btnFoto.setDisable(!hay);
        btnRango.setDisable(!hay);
        boxSiguiente.setVisible(hay);
        boxSiguiente.setManaged(hay);
        lblTarjetaMenu.setText(hay ? "●  " + t.nombre() : "○  Sin tarjeta");
        lblTarjetaMenu.getStyleClass().removeAll("menu-ok");
        if (hay) {
            lblTarjetaMenu.getStyleClass().add("menu-ok");
        } else if (!paneConectar.isVisible()) {
            mostrar("conectar");
        }
    }
}
