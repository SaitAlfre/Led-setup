package com.ejemplo.pantallasled.ui;

import javafx.geometry.Rectangle2D;
import javafx.scene.Group;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.paint.Color;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;

/**
 * Ventana sin bordes en la esquina 0,0 del monitor que va a la emisora. Muestra el dibujo de la deteccion por
 * camara (numeracion, destello o comprobacion) pixel a pixel, tambien con el zoom de Windows (125 %, 150 %).
 * Esc la cierra.
 */
@Component
public class SaDuJoErVentanaNumeracion {

    private Stage stage;
    private ImageView vista;

    public boolean saDuJoErEstaAbierta() {
        return stage != null && stage.isShowing();
    }

    /** Resolucion real (pixeles de la salida de video) de un monitor. */
    public static int[] saDuJoErResolucion(Screen saDuJoErPantalla) {
        Rectangle2D saDuJoErB = saDuJoErPantalla.getBounds();
        return new int[]{(int) Math.round(saDuJoErB.getWidth() * saDuJoErPantalla.getOutputScaleX()),
                (int) Math.round(saDuJoErB.getHeight() * saDuJoErPantalla.getOutputScaleY())};
    }

    public void saDuJoErMostrar(Screen saDuJoErPantalla, byte[] saDuJoErPng) {
        Image saDuJoErImg = new Image(new ByteArrayInputStream(saDuJoErPng));
        double saDuJoErEscala = saDuJoErPantalla.getOutputScaleX();
        Rectangle2D saDuJoErB = saDuJoErPantalla.getBounds();
        if (stage == null) {
            stage = new Stage(StageStyle.UNDECORATED);
            stage.setTitle("LED Setup - detección por cámara");
            stage.setAlwaysOnTop(true);
            vista = new ImageView();
            vista.setSmooth(false);
            Scene saDuJoErScene = new Scene(new Group(vista), Color.BLACK);
            saDuJoErScene.setOnKeyPressed(saDuJoErE -> {
                if (saDuJoErE.getCode() == KeyCode.ESCAPE) {
                    saDuJoErCerrar();
                }
            });
            stage.setScene(saDuJoErScene);
        }
        vista.setImage(saDuJoErImg);
        vista.setFitWidth(saDuJoErImg.getWidth() / saDuJoErEscala);
        vista.setFitHeight(saDuJoErImg.getHeight() / saDuJoErEscala);
        stage.setX(saDuJoErB.getMinX());
        stage.setY(saDuJoErB.getMinY());
        stage.setWidth(saDuJoErB.getWidth());
        stage.setHeight(saDuJoErB.getHeight());
        stage.show();
        stage.toFront();
    }

    public void saDuJoErCerrar() {
        if (stage != null) {
            stage.hide();
        }
    }
}
