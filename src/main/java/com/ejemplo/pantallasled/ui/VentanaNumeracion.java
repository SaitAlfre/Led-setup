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
public class VentanaNumeracion {

    private Stage stage;
    private ImageView vista;

    public boolean estaAbierta() {
        return stage != null && stage.isShowing();
    }

    /** Resolucion real (pixeles de la salida de video) de un monitor. */
    public static int[] resolucion(Screen pantalla) {
        Rectangle2D b = pantalla.getBounds();
        return new int[]{(int) Math.round(b.getWidth() * pantalla.getOutputScaleX()),
                (int) Math.round(b.getHeight() * pantalla.getOutputScaleY())};
    }

    public void mostrar(Screen pantalla, byte[] png) {
        Image img = new Image(new ByteArrayInputStream(png));
        double escala = pantalla.getOutputScaleX();
        Rectangle2D b = pantalla.getBounds();
        if (stage == null) {
            stage = new Stage(StageStyle.UNDECORATED);
            stage.setTitle("LED Setup - detección por cámara");
            stage.setAlwaysOnTop(true);
            vista = new ImageView();
            vista.setSmooth(false);
            Scene scene = new Scene(new Group(vista), Color.BLACK);
            scene.setOnKeyPressed(e -> {
                if (e.getCode() == KeyCode.ESCAPE) {
                    cerrar();
                }
            });
            stage.setScene(scene);
        }
        vista.setImage(img);
        vista.setFitWidth(img.getWidth() / escala);
        vista.setFitHeight(img.getHeight() / escala);
        stage.setX(b.getMinX());
        stage.setY(b.getMinY());
        stage.setWidth(b.getWidth());
        stage.setHeight(b.getHeight());
        stage.show();
        stage.toFront();
    }

    public void cerrar() {
        if (stage != null) {
            stage.hide();
        }
    }
}
