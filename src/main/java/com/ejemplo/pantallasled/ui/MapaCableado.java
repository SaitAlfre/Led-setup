package com.ejemplo.pantallasled.ui;

import com.ejemplo.pantallasled.model.EstadoGabinete;
import com.ejemplo.pantallasled.model.Gabinete;
import com.ejemplo.pantallasled.model.Pieza;
import com.ejemplo.pantallasled.model.ResultadoPantalla;
import javafx.geometry.VPos;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Dibuja la pantalla con sus gabinetes, el color de cada puerto y el recorrido del cable.
 * Se redibuja solo al cambiar de tamano. "Vista desde atrás" espeja las columnas,
 * que es como lo ve el tecnico cuando conecta los cables.
 */
public class MapaCableado extends Region {

    private static final Color FONDO = Color.web("#0a0d11");
    private static final Color TEXTO = Color.web("#e6edf3");
    private static final Color SUAVE = Color.web("#8b98a5");

    private final Canvas canvas = new Canvas();
    private ResultadoPantalla resultado;
    private int modulosX = 1;
    private int modulosY = 1;
    private boolean vistaAtras;
    private Gabinete resaltado;
    private List<Pieza> piezas = List.of();
    private Consumer<Gabinete> alPasarEncima = g -> { };
    private Consumer<Gabinete> alHacerClic;
    private Function<Gabinete, EstadoGabinete> marcas;

    // geometria del ultimo dibujo (para saber que gabinete esta bajo el raton)
    private double ox, oy, celdaW, celdaH;

    public MapaCableado() {
        getChildren().add(canvas);
        getStyleClass().add("mapa-cableado");
        setMinSize(300, 220);
        canvas.setOnMouseMoved(e -> {
            Gabinete g = buscar(e.getX(), e.getY());
            if (g != resaltado) {
                resaltado = g;
                alPasarEncima.accept(g);
                dibujar();
            }
        });
        canvas.setOnMouseClicked(e -> {
            Gabinete g = buscar(e.getX(), e.getY());
            if (g != null && alHacerClic != null) {
                alHacerClic.accept(g);
                dibujar();
            }
        });
        canvas.setOnMouseExited(e -> {
            resaltado = null;
            alPasarEncima.accept(null);
            dibujar();
        });
    }

    public void mostrar(ResultadoPantalla r, int modulosX, int modulosY, boolean vistaAtras) {
        mostrar(r, modulosX, modulosY, vistaAtras, List.of());
    }

    /** Igual que mostrar, y ademas dibuja el contorno y el nombre de cada pieza (lingotes, pantalla general). */
    public void mostrar(ResultadoPantalla r, int modulosX, int modulosY, boolean vistaAtras, List<Pieza> piezas) {
        this.piezas = piezas == null ? List.of() : List.copyOf(piezas);
        this.resultado = r;
        this.modulosX = modulosX;
        this.modulosY = modulosY;
        this.vistaAtras = vistaAtras;
        this.resaltado = null;
        dibujar();
    }

    public void setAlPasarEncima(Consumer<Gabinete> accion) {
        this.alPasarEncima = accion == null ? g -> { } : accion;
    }

    /** Modo prueba de fallas: cada clic cambia la marca del gabinete. */
    public void setModoFallas(Function<Gabinete, EstadoGabinete> marcas, Consumer<Gabinete> alHacerClic) {
        this.marcas = marcas;
        this.alHacerClic = alHacerClic;
        canvas.setCursor(javafx.scene.Cursor.HAND);
    }

    public void redibujar() {
        dibujar();
    }

    /** Imagen del mapa en alta resolucion (para el PNG y el informe). */
    public WritableImage imagen(int ancho, int alto) {
        Canvas c = new Canvas(ancho, alto);
        Gabinete antes = resaltado;
        resaltado = null;
        pintar(c.getGraphicsContext2D(), ancho, alto);
        resaltado = antes;
        dibujar();
        SnapshotParameters sp = new SnapshotParameters();
        sp.setFill(FONDO);
        return c.snapshot(sp, null);
    }

    @Override
    protected void layoutChildren() {
        double w = getWidth();
        double h = getHeight();
        if (canvas.getWidth() != w || canvas.getHeight() != h) {
            canvas.setWidth(w);
            canvas.setHeight(h);
            dibujar();
        }
    }

    private void dibujar() {
        pintar(canvas.getGraphicsContext2D(), canvas.getWidth(), canvas.getHeight());
    }

    private void pintar(GraphicsContext g, double w, double h) {
        g.setFill(FONDO);
        g.fillRect(0, 0, w, h);
        if (resultado == null || w < 10 || h < 10) {
            return;
        }
        int cols = resultado.columnas();
        int filas = resultado.filas();

        double margenX = 40;
        double margenArriba = 34;
        double margenAbajo = 46;
        double proporcion = (double) resultado.gabineteMmY() / resultado.gabineteMmX();
        celdaW = Math.min((w - margenX * 2) / cols, (h - margenArriba - margenAbajo) / filas / proporcion);
        celdaH = celdaW * proporcion;
        ox = (w - celdaW * cols) / 2;
        oy = margenArriba + (h - margenArriba - margenAbajo - celdaH * filas) / 2;

        // titulo de la vista
        g.setTextAlign(TextAlignment.LEFT);
        g.setTextBaseline(VPos.TOP);
        g.setFont(Font.font("System", FontWeight.BOLD, 11));
        g.setFill(SUAVE);
        g.fillText(vistaAtras ? "VISTA DESDE ATRÁS (lado de los cables)" : "VISTA DE FRENTE (como en NovaLCT)", 10, 8);

        // numeros de columna y fila
        g.setFont(Font.font("System", 10));
        g.setTextAlign(TextAlignment.CENTER);
        g.setTextBaseline(VPos.BOTTOM);
        int pasoEtiqueta = Math.max(1, (int) Math.ceil(18 / celdaW));
        for (int c = 0; c < cols; c += pasoEtiqueta) {
            g.fillText(String.valueOf(c + 1), xCelda(c) + celdaW / 2, oy - 4);
        }
        g.setTextAlign(TextAlignment.RIGHT);
        g.setTextBaseline(VPos.CENTER);
        int pasoFila = Math.max(1, (int) Math.ceil(14 / celdaH));
        for (int f = 0; f < filas; f += pasoFila) {
            g.fillText(String.valueOf(f + 1), ox - 6, oy + f * celdaH + celdaH / 2);
        }

        double hueco = Math.min(3, celdaW * 0.06);
        boolean conTexto = celdaW >= 34 && celdaH >= 22;

        // gabinetes
        for (Gabinete gab : resultado.recorrido()) {
            Color color = ColoresPuerto.color(gab.puerto());
            double x = xCelda(gab.columna()) + hueco;
            double y = oy + gab.fila() * celdaH + hueco;
            double cw = celdaW - hueco * 2;
            double ch = celdaH - hueco * 2;
            boolean activo = gab.equals(resaltado);
            g.setFill(color.deriveColor(0, 1, 1, activo ? 0.45 : 0.18));
            g.fillRect(x, y, cw, ch);
            // division de modulos dentro del gabinete
            if (cw / modulosX > 6 && ch / modulosY > 6) {
                g.setStroke(color.deriveColor(0, 1, 1, 0.22));
                g.setLineWidth(0.8);
                for (int i = 1; i < modulosX; i++) {
                    g.strokeLine(x + cw * i / modulosX, y, x + cw * i / modulosX, y + ch);
                }
                for (int i = 1; i < modulosY; i++) {
                    g.strokeLine(x, y + ch * i / modulosY, x + cw, y + ch * i / modulosY);
                }
            }
            g.setStroke(color);
            g.setLineWidth(activo ? 2.5 : 1.3);
            g.strokeRect(x, y, cw, ch);
        }

        // contorno de cada pieza (pantalla por piezas)
        for (int i = 0; i < piezas.size(); i++) {
            Pieza pz = piezas.get(i);
            if (pz.getAncho() < 1 || pz.getAlto() < 1) {
                continue;
            }
            double x1 = Math.min(xCelda(pz.getColumna()), xCelda(pz.getColumna() + pz.getAncho() - 1));
            double y1 = oy + pz.getFila() * celdaH;
            g.setStroke(Color.web("#ffffff", 0.75));
            g.setLineWidth(1.5);
            g.setLineDashes(6, 4);
            g.strokeRect(x1 - 1, y1 - 1, pz.getAncho() * celdaW + 2, pz.getAlto() * celdaH + 2);
            g.setLineDashes((double[]) null);
        }

        // cables: flecha de cada gabinete al siguiente del mismo puerto
        g.setLineCap(StrokeLineCap.ROUND);
        Gabinete anterior = null;
        for (Gabinete gab : resultado.recorrido()) {
            if (anterior != null && anterior.puerto() == gab.puerto()) {
                Color color = ColoresPuerto.color(gab.puerto());
                double[] a = centro(anterior);
                double[] b = centro(gab);
                g.setStroke(color);
                g.setLineWidth(Math.max(1.5, Math.min(3, celdaW / 20)));
                g.strokeLine(a[0], a[1], b[0], b[1]);
                flecha(g, a, b, color);
            }
            anterior = gab;
        }

        // etiquetas encima de los cables, con fondo para que se lean
        if (conTexto) {
            Font fuente = Font.font("System", FontWeight.BOLD, Math.max(9, Math.min(12, celdaW / 5.5)));
            g.setFont(fuente);
            g.setTextAlign(TextAlignment.CENTER);
            g.setTextBaseline(VPos.TOP);
            Text medidor = new Text();
            medidor.setFont(fuente);
            for (Gabinete gab : resultado.recorrido()) {
                medidor.setText(gab.etiqueta());
                double tw = medidor.getLayoutBounds().getWidth() + 8;
                double th = medidor.getLayoutBounds().getHeight() + 2;
                double cx = xCelda(gab.columna()) + celdaW / 2;
                double ty = oy + gab.fila() * celdaH + hueco + 3;
                g.setFill(Color.web("#0a0d11", 0.85));
                g.fillRoundRect(cx - tw / 2, ty - 1, tw, th, 6, 6);
                g.setFill(TEXTO);
                g.fillText(gab.etiqueta(), cx, ty);
            }
        }

        // nombre de cada pieza, abajo de su contorno
        if (!piezas.isEmpty()) {
            g.setFont(Font.font("System", FontWeight.BOLD, 11));
            g.setTextAlign(TextAlignment.CENTER);
            g.setTextBaseline(VPos.TOP);
            for (int i = 0; i < piezas.size(); i++) {
                Pieza pz = piezas.get(i);
                if (pz.getAncho() < 1 || pz.getAlto() < 1) {
                    continue;
                }
                double x1 = Math.min(xCelda(pz.getColumna()), xCelda(pz.getColumna() + pz.getAncho() - 1));
                double xc = x1 + pz.getAncho() * celdaW / 2;
                double yb = oy + (pz.getFila() + pz.getAlto()) * celdaH + 4;
                String t = (i + 1) + ". " + pz.getNombre();
                double tw = t.length() * 7 + 10;
                g.setFill(Color.web("#ffffff", 0.9));
                g.fillRoundRect(xc - tw / 2, yb, tw, 16, 8, 8);
                g.setFill(Color.web("#0a0d11"));
                g.fillText(t, xc, yb + 1);
            }
        }

        // marcas de la prueba de fallas
        if (marcas != null) {
            for (Gabinete gab : resultado.recorrido()) {
                EstadoGabinete m = marcas.apply(gab);
                if (m == EstadoGabinete.BIEN) {
                    continue;
                }
                double x = xCelda(gab.columna()) + hueco;
                double y = oy + gab.fila() * celdaH + hueco;
                double cw = celdaW - hueco * 2;
                double ch = celdaH - hueco * 2;
                if (m == EstadoGabinete.APAGADO) {
                    g.setFill(Color.web("#000000", 0.82));
                    g.fillRect(x, y, cw, ch);
                    g.setStroke(Color.web("#f85149"));
                    g.setLineWidth(3);
                    g.strokeLine(x + cw * 0.2, y + ch * 0.2, x + cw * 0.8, y + ch * 0.8);
                    g.strokeLine(x + cw * 0.8, y + ch * 0.2, x + cw * 0.2, y + ch * 0.8);
                } else {
                    g.setStroke(Color.web("#ff4fd8"));
                    g.setLineWidth(2);
                    for (double d = -ch; d < cw; d += 9) {
                        double x1 = x + Math.max(0, d);
                        double y1 = y + Math.max(0, -d);
                        double len = Math.min(cw - Math.max(0, d), ch - Math.max(0, -d));
                        g.strokeLine(x1, y1, x1 + len, y1 + len);
                    }
                }
                g.setStroke(Color.web("#f85149"));
                g.setLineWidth(2.5);
                g.strokeRect(x, y, cw, ch);
            }
        }

        // entrada de cada puerto: cable que viene desde la emisora
        g.setFont(Font.font("System", FontWeight.BOLD, 11));
        for (Gabinete gab : resultado.recorrido()) {
            if (gab.orden() != 1) {
                continue;
            }
            Color color = ColoresPuerto.color(gab.puerto());
            double[] c = centro(gab);
            boolean abajo = gab.fila() >= filas / 2.0 - 0.01;
            double borde = abajo ? oy + filas * celdaH + (piezas.isEmpty() ? 18 : 30) : oy - 18;
            g.setStroke(color);
            g.setLineWidth(2.5);
            g.setLineDashes(5, 4);
            g.strokeLine(c[0], c[1], c[0], borde);
            g.setLineDashes((double[]) null);
            double radio = Math.max(4, Math.min(7, celdaW / 8));
            g.setFill(Color.WHITE);
            g.fillOval(c[0] - radio, c[1] - radio, radio * 2, radio * 2);
            g.setFill(color);
            g.setTextAlign(TextAlignment.CENTER);
            g.setTextBaseline(abajo ? VPos.TOP : VPos.BOTTOM);
            g.fillText("Puerto " + gab.puerto(), c[0], abajo ? borde + 2 : borde - 2);
        }
    }

    private double xCelda(int columna) {
        int c = vistaAtras ? resultado.columnas() - 1 - columna : columna;
        return ox + c * celdaW;
    }

    private double[] centro(Gabinete g) {
        return new double[]{xCelda(g.columna()) + celdaW / 2, oy + g.fila() * celdaH + celdaH / 2 + Math.min(6, celdaH * 0.12)};
    }

    private void flecha(GraphicsContext g, double[] a, double[] b, Color color) {
        double ang = Math.atan2(b[1] - a[1], b[0] - a[0]);
        double mx = (a[0] + b[0]) / 2;
        double my = (a[1] + b[1]) / 2;
        double t = Math.max(5, Math.min(9, celdaW / 7));
        g.setFill(color);
        g.fillPolygon(
                new double[]{mx + t * Math.cos(ang), mx + t * Math.cos(ang + 2.5), mx + t * Math.cos(ang - 2.5)},
                new double[]{my + t * Math.sin(ang), my + t * Math.sin(ang + 2.5), my + t * Math.sin(ang - 2.5)},
                3);
    }

    private Gabinete buscar(double x, double y) {
        if (resultado == null || celdaW <= 0) {
            return null;
        }
        int cVista = (int) Math.floor((x - ox) / celdaW);
        int fila = (int) Math.floor((y - oy) / celdaH);
        if (cVista < 0 || fila < 0 || cVista >= resultado.columnas() || fila >= resultado.filas()) {
            return null;
        }
        int col = vistaAtras ? resultado.columnas() - 1 - cVista : cVista;
        return resultado.recorrido().stream()
                .filter(g -> g.columna() == col && g.fila() == fila)
                .findFirst().orElse(null);
    }
}
