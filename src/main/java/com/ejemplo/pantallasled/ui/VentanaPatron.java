package com.ejemplo.pantallasled.ui;

import com.ejemplo.pantallasled.model.Gabinete;
import com.ejemplo.pantallasled.model.ResultadoPantalla;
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
public class VentanaPatron {

    public enum Modo { NUMEROS, RECORRIDO, ROJO, VERDE, AZUL, BLANCO }

    private Stage stage;
    private Canvas canvas;
    private ResultadoPantalla resultado;
    private Modo modo = Modo.NUMEROS;
    private int indice;
    private double escala = 1;
    private final Timeline auto = new Timeline();
    private Consumer<String> alCambiar = t -> { };

    public void setAlCambiar(Consumer<String> alCambiar) {
        this.alCambiar = alCambiar;
    }

    public boolean estaAbierta() {
        return stage != null && stage.isShowing();
    }

    public void mostrar(Screen pantalla, ResultadoPantalla r, Modo nuevoModo) {
        this.resultado = r;
        this.modo = nuevoModo;
        if (nuevoModo == Modo.RECORRIDO) {
            indice = 0;
        }
        // Windows puede tener zoom (125 %, 150 %): se convierte a pixeles reales de la salida
        escala = pantalla.getOutputScaleX();
        double w = r.resolucionX() / escala;
        double h = r.resolucionY() / escala;
        Rectangle2D b = pantalla.getBounds();
        if (stage == null) {
            stage = new Stage(StageStyle.UNDECORATED);
            stage.setTitle("Patron de prueba LED");
            stage.setAlwaysOnTop(true);
            canvas = new Canvas();
            Scene scene = new Scene(new Group(canvas), Color.BLACK);
            scene.setOnKeyPressed(e -> {
                KeyCode k = e.getCode();
                switch (k) {
                    case ESCAPE -> cerrar();
                    case RIGHT, SPACE, DOWN, ENTER -> mover(1);
                    case LEFT, UP, BACK_SPACE -> mover(-1);
                    case N -> cambiarModo(Modo.NUMEROS);
                    case R -> cambiarModo(Modo.RECORRIDO);
                    case DIGIT1, NUMPAD1 -> cambiarModo(Modo.ROJO);
                    case DIGIT2, NUMPAD2 -> cambiarModo(Modo.VERDE);
                    case DIGIT3, NUMPAD3 -> cambiarModo(Modo.AZUL);
                    case DIGIT4, NUMPAD4 -> cambiarModo(Modo.BLANCO);
                    default -> { }
                }
            });
            stage.setScene(scene);
        }
        canvas.setWidth(w);
        canvas.setHeight(h);
        stage.setX(b.getMinX());
        stage.setY(b.getMinY());
        stage.setWidth(w);
        stage.setHeight(h);
        stage.show();
        stage.toFront();
        stage.requestFocus();
        dibujar();
    }

    public void cambiarModo(Modo m) {
        if (m == Modo.RECORRIDO && modo != Modo.RECORRIDO) {
            indice = 0;
        }
        modo = m;
        dibujar();
    }

    public void mover(int paso) {
        if (resultado == null) {
            return;
        }
        if (modo != Modo.RECORRIDO) {
            modo = Modo.RECORRIDO;
        }
        int n = resultado.recorrido().size();
        indice = Math.floorMod(indice + paso, n);
        dibujar();
    }

    /** Avanza solo cada {@code ms} milisegundos (0 = detener). */
    public void automatico(int ms) {
        auto.stop();
        auto.getKeyFrames().clear();
        if (ms > 0) {
            auto.getKeyFrames().add(new KeyFrame(Duration.millis(ms), e -> mover(1)));
            auto.setCycleCount(Timeline.INDEFINITE);
            auto.play();
        }
    }

    public void cerrar() {
        auto.stop();
        if (stage != null) {
            stage.hide();
        }
        alCambiar.accept("Patrón cerrado.");
    }

    private void dibujar() {
        if (resultado == null || canvas == null) {
            return;
        }
        GraphicsContext g = canvas.getGraphicsContext2D();
        double w = canvas.getWidth();
        double h = canvas.getHeight();
        g.setFill(Color.BLACK);
        g.fillRect(0, 0, w, h);
        switch (modo) {
            case ROJO -> llenar(g, Color.RED, w, h, "Rojo al 100 %: busca módulos o columnas sin rojo");
            case VERDE -> llenar(g, Color.LIME, w, h, "Verde al 100 %: busca módulos o columnas sin verde");
            case AZUL -> llenar(g, Color.BLUE, w, h, "Azul al 100 %: busca módulos o columnas sin azul");
            case BLANCO -> llenar(g, Color.WHITE, w, h, "Blanco al 100 %: consumo máximo, revisa que ninguna fuente se apague");
            case NUMEROS -> numeros(g);
            case RECORRIDO -> recorrido(g);
        }
    }

    private void llenar(GraphicsContext g, Color c, double w, double h, String aviso) {
        g.setFill(c);
        g.fillRect(0, 0, w, h);
        alCambiar.accept(aviso);
    }

    private void numeros(GraphicsContext g) {
        pintarNumeros(g, resultado, escala);
        alCambiar.accept("Patrón de números: cada gabinete debe mostrar su número en el lugar correcto. "
                + "Si un número sale en otro sitio, la conexión de pantalla en NovaLCT no coincide con el cableado.");
    }

    /** Dibuja cada gabinete con su color de puerto, su número y su posición (también sirve para Resolume). */
    public static void pintarNumeros(GraphicsContext g, ResultadoPantalla resultado, double escala) {
        for (Gabinete gab : resultado.recorrido()) {
            double x = gab.x() / escala;
            double y = gab.y() / escala;
            double cw = gab.anchoPx() / escala;
            double ch = gab.altoPx() / escala;
            g.setFill(ColoresPuerto.color(gab.puerto()).deriveColor(0, 1, 0.55, 1));
            g.fillRect(x, y, cw, ch);
            g.setStroke(Color.WHITE);
            g.setLineWidth(Math.max(1, 2 / escala));
            g.strokeRect(x + 0.5, y + 0.5, cw - 1, ch - 1);
            texto(g, gab.etiqueta(), x + cw / 2, y + ch * 0.42, Math.min(cw, ch) * 0.26, Color.WHITE);
            texto(g, "C" + (gab.columna() + 1) + " F" + (gab.fila() + 1), x + cw / 2, y + ch * 0.74,
                    Math.min(cw, ch) * 0.15, Color.web("#ffffffcc"));
        }
    }

    private void recorrido(GraphicsContext g) {
        Gabinete actual = resultado.recorrido().get(indice);
        for (Gabinete gab : resultado.recorrido()) {
            double x = gab.x() / escala;
            double y = gab.y() / escala;
            double cw = gab.anchoPx() / escala;
            double ch = gab.altoPx() / escala;
            boolean yaPaso = gab.puerto() == actual.puerto() && gab.orden() < actual.orden();
            if (gab.equals(actual)) {
                g.setFill(Color.WHITE);
                g.fillRect(x, y, cw, ch);
                texto(g, gab.etiqueta(), x + cw / 2, y + ch / 2, Math.min(cw, ch) * 0.3, Color.BLACK);
            } else if (yaPaso) {
                g.setFill(ColoresPuerto.color(gab.puerto()).deriveColor(0, 1, 0.45, 1));
                g.fillRect(x, y, cw, ch);
            }
        }
        int total = (int) resultado.recorrido().stream().filter(x -> x.puerto() == actual.puerto()).count();
        alCambiar.accept("Puerto " + actual.puerto() + ", gabinete " + actual.orden() + " de " + total
                + " (columna " + (actual.columna() + 1) + ", fila " + (actual.fila() + 1) + "). "
                + "Si este gabinete no se ilumina en blanco, márcalo como apagado.");
    }

    private static void texto(GraphicsContext g, String t, double x, double y, double tam, Color c) {
        g.setFont(Font.font("System", FontWeight.BOLD, Math.max(6, tam)));
        g.setTextAlign(TextAlignment.CENTER);
        g.setTextBaseline(VPos.CENTER);
        g.setFill(c);
        g.fillText(t, x, y);
    }
}
