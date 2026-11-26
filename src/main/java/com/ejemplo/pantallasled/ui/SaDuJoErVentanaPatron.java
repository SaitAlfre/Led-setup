package com.ejemplo.pantallasled.ui;

import com.ejemplo.pantallasled.model.SaDuJoErGabinete;
import com.ejemplo.pantallasled.model.SaDuJoErResultadoPantalla;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.geometry.Rectangle2D;
import javafx.geometry.VPos;
import javafx.scene.Group;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.input.KeyCode;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.util.Duration;
import org.springframework.stereotype.Component;

import java.util.function.Consumer;

/**
 * Ventana sin bordes que se coloca en la esquina superior izquierda del monitor que va a la
 * emisora (X=0, Y=0) y muestra un patron de prueba del tamano exacto de la pantalla LED.
 * Teclas: flechas o espacio = siguiente gabinete, Esc = cerrar, N = numeros, R = recorrido,
 * 1/2/3/4 = rojo, verde, azul, blanco.
 */
@Component
public class SaDuJoErVentanaPatron {

    public enum SaDuJoErModo { NUMEROS, RECORRIDO, ROJO, VERDE, AZUL, BLANCO }

    private Stage stage;
    private Canvas canvas;
    private SaDuJoErResultadoPantalla resultado;
    private SaDuJoErModo modo = SaDuJoErModo.NUMEROS;
    private int indice;
    private double escala = 1;
    private final Timeline auto = new Timeline();
    private Consumer<String> alCambiar = saDuJoErT -> { };

    public void saDuJoErSetAlCambiar(Consumer<String> saDuJoErAlCambiar) {
        this.alCambiar = saDuJoErAlCambiar;
    }

    public boolean saDuJoErEstaAbierta() {
        return stage != null && stage.isShowing();
    }

    public void saDuJoErMostrar(Screen saDuJoErPantalla, SaDuJoErResultadoPantalla saDuJoErR, SaDuJoErModo saDuJoErNuevoModo) {
        this.resultado = saDuJoErR;
        this.modo = saDuJoErNuevoModo;
        if (saDuJoErNuevoModo == SaDuJoErModo.RECORRIDO) {
            indice = 0;
        }
        // Windows puede tener zoom (125 %, 150 %): se convierte a pixeles reales de la salida
        escala = saDuJoErPantalla.getOutputScaleX();
        double saDuJoErW = saDuJoErR.resolucionX() / escala;
        double saDuJoErH = saDuJoErR.resolucionY() / escala;
        Rectangle2D saDuJoErB = saDuJoErPantalla.getBounds();
        if (stage == null) {
            stage = new Stage(StageStyle.UNDECORATED);
            stage.setTitle("Patron de prueba LED");
            stage.setAlwaysOnTop(true);
            canvas = new Canvas();
            Scene saDuJoErScene = new Scene(new Group(canvas), Color.BLACK);
            saDuJoErScene.setOnKeyPressed(saDuJoErE -> {
                KeyCode saDuJoErK = saDuJoErE.getCode();
                switch (saDuJoErK) {
                    case ESCAPE -> saDuJoErCerrar();
                    case RIGHT, SPACE, DOWN, ENTER -> saDuJoErMover(1);
                    case LEFT, UP, BACK_SPACE -> saDuJoErMover(-1);
                    case N -> saDuJoErCambiarModo(SaDuJoErModo.NUMEROS);
                    case R -> saDuJoErCambiarModo(SaDuJoErModo.RECORRIDO);
                    case DIGIT1, NUMPAD1 -> saDuJoErCambiarModo(SaDuJoErModo.ROJO);
                    case DIGIT2, NUMPAD2 -> saDuJoErCambiarModo(SaDuJoErModo.VERDE);
                    case DIGIT3, NUMPAD3 -> saDuJoErCambiarModo(SaDuJoErModo.AZUL);
                    case DIGIT4, NUMPAD4 -> saDuJoErCambiarModo(SaDuJoErModo.BLANCO);
                    default -> { }
                }
            });
            stage.setScene(saDuJoErScene);
        }
        canvas.setWidth(saDuJoErW);
        canvas.setHeight(saDuJoErH);
        stage.setX(saDuJoErB.getMinX());
        stage.setY(saDuJoErB.getMinY());
        stage.setWidth(saDuJoErW);
        stage.setHeight(saDuJoErH);
        stage.show();
        stage.toFront();
        stage.requestFocus();
        saDuJoErDibujar();
    }

    public void saDuJoErCambiarModo(SaDuJoErModo saDuJoErM) {
        if (saDuJoErM == SaDuJoErModo.RECORRIDO && modo != SaDuJoErModo.RECORRIDO) {
            indice = 0;
        }
        modo = saDuJoErM;
        saDuJoErDibujar();
    }

    public void saDuJoErMover(int saDuJoErPaso) {
        if (resultado == null) {
            return;
        }
        if (modo != SaDuJoErModo.RECORRIDO) {
            modo = SaDuJoErModo.RECORRIDO;
        }
        int saDuJoErN = resultado.recorrido().size();
        indice = Math.floorMod(indice + saDuJoErPaso, saDuJoErN);
        saDuJoErDibujar();
    }

    /** Avanza solo cada {@code ms} milisegundos (0 = detener). */
    public void saDuJoErAutomatico(int saDuJoErMs) {
        auto.stop();
        auto.getKeyFrames().clear();
        if (saDuJoErMs > 0) {
            auto.getKeyFrames().add(new KeyFrame(Duration.millis(saDuJoErMs), saDuJoErE -> saDuJoErMover(1)));
            auto.setCycleCount(Timeline.INDEFINITE);
            auto.play();
        }
    }

    public void saDuJoErCerrar() {
        auto.stop();
        if (stage != null) {
            stage.hide();
        }
        alCambiar.accept("Patrón cerrado.");
    }

    private void saDuJoErDibujar() {
        if (resultado == null || canvas == null) {
            return;
        }
        GraphicsContext saDuJoErG = canvas.getGraphicsContext2D();
        double saDuJoErW = canvas.getWidth();
        double saDuJoErH = canvas.getHeight();
        saDuJoErG.setFill(Color.BLACK);
        saDuJoErG.fillRect(0, 0, saDuJoErW, saDuJoErH);
        switch (modo) {
            case ROJO -> saDuJoErLlenar(saDuJoErG, Color.RED, saDuJoErW, saDuJoErH, "Rojo al 100 %: busca módulos o columnas sin rojo");
            case VERDE -> saDuJoErLlenar(saDuJoErG, Color.LIME, saDuJoErW, saDuJoErH, "Verde al 100 %: busca módulos o columnas sin verde");
            case AZUL -> saDuJoErLlenar(saDuJoErG, Color.BLUE, saDuJoErW, saDuJoErH, "Azul al 100 %: busca módulos o columnas sin azul");
            case BLANCO -> saDuJoErLlenar(saDuJoErG, Color.WHITE, saDuJoErW, saDuJoErH, "Blanco al 100 %: consumo máximo, revisa que ninguna fuente se apague");
            case NUMEROS -> saDuJoErNumeros(saDuJoErG);
            case RECORRIDO -> saDuJoErRecorrido(saDuJoErG);
        }
    }

    private void saDuJoErLlenar(GraphicsContext saDuJoErG, Color saDuJoErC, double saDuJoErW, double saDuJoErH, String saDuJoErAviso) {
        saDuJoErG.setFill(saDuJoErC);
        saDuJoErG.fillRect(0, 0, saDuJoErW, saDuJoErH);
        alCambiar.accept(saDuJoErAviso);
    }

    private void saDuJoErNumeros(GraphicsContext saDuJoErG) {
        saDuJoErPintarNumeros(saDuJoErG, resultado, escala);
        alCambiar.accept("Patrón de números: cada gabinete debe mostrar su número en el lugar correcto. "
                + "Si un número sale en otro sitio, la conexión de pantalla en NovaLCT no coincide con el cableado.");
    }

    /** Dibuja cada gabinete con su color de puerto, su número y su posición (también sirve para Resolume). */
    public static void saDuJoErPintarNumeros(GraphicsContext saDuJoErG, SaDuJoErResultadoPantalla saDuJoErResultado, double saDuJoErEscala) {
        for (SaDuJoErGabinete saDuJoErGab : saDuJoErResultado.recorrido()) {
            double saDuJoErX = saDuJoErGab.x() / saDuJoErEscala;
            double saDuJoErY = saDuJoErGab.y() / saDuJoErEscala;
            double saDuJoErCw = saDuJoErGab.anchoPx() / saDuJoErEscala;
            double saDuJoErCh = saDuJoErGab.altoPx() / saDuJoErEscala;
            saDuJoErG.setFill(SaDuJoErColoresPuerto.saDuJoErColor(saDuJoErGab.puerto()).deriveColor(0, 1, 0.55, 1));
            saDuJoErG.fillRect(saDuJoErX, saDuJoErY, saDuJoErCw, saDuJoErCh);
            saDuJoErG.setStroke(Color.WHITE);
            saDuJoErG.setLineWidth(Math.max(1, 2 / saDuJoErEscala));
            saDuJoErG.strokeRect(saDuJoErX + 0.5, saDuJoErY + 0.5, saDuJoErCw - 1, saDuJoErCh - 1);
            saDuJoErTexto(saDuJoErG, saDuJoErGab.saDuJoErEtiqueta(), saDuJoErX + saDuJoErCw / 2, saDuJoErY + saDuJoErCh * 0.42, Math.min(saDuJoErCw, saDuJoErCh) * 0.26, Color.WHITE);
            saDuJoErTexto(saDuJoErG, "C" + (saDuJoErGab.columna() + 1) + " F" + (saDuJoErGab.fila() + 1), saDuJoErX + saDuJoErCw / 2, saDuJoErY + saDuJoErCh * 0.74,
                    Math.min(saDuJoErCw, saDuJoErCh) * 0.15, Color.web("#ffffffcc"));
        }
    }

    private void saDuJoErRecorrido(GraphicsContext saDuJoErG) {
        SaDuJoErGabinete saDuJoErActual = resultado.recorrido().get(indice);
        for (SaDuJoErGabinete saDuJoErGab : resultado.recorrido()) {
            double saDuJoErX = saDuJoErGab.x() / escala;
            double saDuJoErY = saDuJoErGab.y() / escala;
            double saDuJoErCw = saDuJoErGab.anchoPx() / escala;
            double saDuJoErCh = saDuJoErGab.altoPx() / escala;
            boolean saDuJoErYaPaso = saDuJoErGab.puerto() == saDuJoErActual.puerto() && saDuJoErGab.orden() < saDuJoErActual.orden();
            if (saDuJoErGab.equals(saDuJoErActual)) {
                saDuJoErG.setFill(Color.WHITE);
                saDuJoErG.fillRect(saDuJoErX, saDuJoErY, saDuJoErCw, saDuJoErCh);
                saDuJoErTexto(saDuJoErG, saDuJoErGab.saDuJoErEtiqueta(), saDuJoErX + saDuJoErCw / 2, saDuJoErY + saDuJoErCh / 2, Math.min(saDuJoErCw, saDuJoErCh) * 0.3, Color.BLACK);
            } else if (saDuJoErYaPaso) {
                saDuJoErG.setFill(SaDuJoErColoresPuerto.saDuJoErColor(saDuJoErGab.puerto()).deriveColor(0, 1, 0.45, 1));
                saDuJoErG.fillRect(saDuJoErX, saDuJoErY, saDuJoErCw, saDuJoErCh);
            }
        }
        int saDuJoErTotal = (int) resultado.recorrido().stream().filter(saDuJoErX -> saDuJoErX.puerto() == saDuJoErActual.puerto()).count();
        alCambiar.accept("Puerto " + saDuJoErActual.puerto() + ", gabinete " + saDuJoErActual.orden() + " de " + saDuJoErTotal
                + " (columna " + (saDuJoErActual.columna() + 1) + ", fila " + (saDuJoErActual.fila() + 1) + "). "
                + "Si este gabinete no se ilumina en blanco, márcalo como apagado.");
    }

    private static void saDuJoErTexto(GraphicsContext saDuJoErG, String saDuJoErT, double saDuJoErX, double saDuJoErY, double saDuJoErTam, Color saDuJoErC) {
        saDuJoErG.setFont(Font.font("System", FontWeight.BOLD, Math.max(6, saDuJoErTam)));
        saDuJoErG.setTextAlign(TextAlignment.CENTER);
        saDuJoErG.setTextBaseline(VPos.CENTER);
        saDuJoErG.setFill(saDuJoErC);
        saDuJoErG.fillText(saDuJoErT, saDuJoErX, saDuJoErY);
    }
}
