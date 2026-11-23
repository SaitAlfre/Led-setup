package com.ejemplo.pantallasled.controller;

import com.ejemplo.pantallasled.ui.EstadoSesion;
import com.ejemplo.pantallasled.ui.Notificador;
import javafx.fxml.FXML;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.layout.VBox;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class MainController {

    private final Notificador notificador;
    private final EstadoSesion estado;

    @FXML
    private TabPane pestanas;
    @FXML
    private Tab tabDisenador;
    @FXML
    private VBox zonaNotificaciones;

    @FXML
    public void initialize() {
        notificador.registrar(zonaNotificaciones);
        // Al abrir un proyecto desde "Mis proyectos" se salta al disenador.
        estado.abrirProperty().addListener((o, a, p) -> {
            if (p != null) {
                pestanas.getSelectionModel().select(tabDisenador);
            }
        });
    }
}
