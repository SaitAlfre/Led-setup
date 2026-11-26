package com.ejemplo.pantallasled.controller;

import com.ejemplo.pantallasled.ui.SaDuJoErEstadoSesion;
import com.ejemplo.pantallasled.ui.SaDuJoErNotificador;
import javafx.fxml.FXML;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.layout.VBox;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class SaDuJoErMainController {

    private final SaDuJoErNotificador notificador;
    private final SaDuJoErEstadoSesion estado;

    @FXML
    private TabPane pestanas;
    @FXML
    private Tab tabDisenador;
    @FXML
    private VBox zonaNotificaciones;

    @FXML
    public void initialize() {
        notificador.saDuJoErRegistrar(zonaNotificaciones);
        // Al abrir un proyecto desde "Mis proyectos" se salta al disenador.
        estado.saDuJoErAbrirProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErP) -> {
            if (saDuJoErP != null) {
                pestanas.getSelectionModel().select(tabDisenador);
            }
        });
    }
}
