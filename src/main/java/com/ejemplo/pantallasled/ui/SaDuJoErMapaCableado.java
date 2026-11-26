package com.ejemplo.pantallasled.ui;

import com.ejemplo.pantallasled.model.SaDuJoErEstadoGabinete;
import com.ejemplo.pantallasled.model.SaDuJoErGabinete;
import com.ejemplo.pantallasled.model.SaDuJoErPieza;
import com.ejemplo.pantallasled.model.SaDuJoErResultadoPantalla;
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
public class SaDuJoErMapaCableado extends Region {

    private static final Color FONDO = Color.web("#0a0d11");
    private static final Color TEXTO = Color.web("#e6edf3");
    private static final Color SUAVE = Color.web("#8b98a5");

    private final Canvas canvas = new Canvas();
    private SaDuJoErResultadoPantalla resultado;
    private int modulosX = 1;
    private int modulosY = 1;
    private boolean vistaAtras;
    private SaDuJoErGabinete resaltado;
    private List<SaDuJoErPieza> piezas = List.of();
    private Consumer<SaDuJoErGabinete> alPasarEncima = saDuJoErG -> { };
    private Consumer<SaDuJoErGabinete> alHacerClic;
    private Function<SaDuJoErGabinete, SaDuJoErEstadoGabinete> marcas;

    // geometria del ultimo dibujo (para saber que gabinete esta bajo el raton)
    private double ox, oy, celdaW, celdaH;

    public SaDuJoErMapaCableado() {
        getChildren().add(canvas);
        getStyleClass().add("mapa-cableado");
        setMinSize(300, 220);
        canvas.setOnMouseMoved(saDuJoErE -> {
            SaDuJoErGabinete saDuJoErG = saDuJoErBuscar(saDuJoErE.getX(), saDuJoErE.getY());
            if (saDuJoErG != resaltado) {
                resaltado = saDuJoErG;
                alPasarEncima.accept(saDuJoErG);
                saDuJoErDibujar();
            }
        });
        canvas.setOnMouseClicked(saDuJoErE -> {
            SaDuJoErGabinete saDuJoErG = saDuJoErBuscar(saDuJoErE.getX(), saDuJoErE.getY());
            if (saDuJoErG != null && alHacerClic != null) {
                alHacerClic.accept(saDuJoErG);
                saDuJoErDibujar();
            }
        });
        canvas.setOnMouseExited(saDuJoErE -> {
            resaltado = null;
            alPasarEncima.accept(null);
            saDuJoErDibujar();
        });
    }

    public void saDuJoErMostrar(SaDuJoErResultadoPantalla saDuJoErR, int saDuJoErModulosX, int saDuJoErModulosY, boolean saDuJoErVistaAtras) {
        saDuJoErMostrar(saDuJoErR, saDuJoErModulosX, saDuJoErModulosY, saDuJoErVistaAtras, List.of());
    }

    /** Igual que mostrar, y ademas dibuja el contorno y el nombre de cada pieza (lingotes, pantalla general). */
    public void saDuJoErMostrar(SaDuJoErResultadoPantalla saDuJoErR, int saDuJoErModulosX, int saDuJoErModulosY, boolean saDuJoErVistaAtras, List<SaDuJoErPieza> saDuJoErPiezas) {
        this.piezas = saDuJoErPiezas == null ? List.of() : List.copyOf(saDuJoErPiezas);
        this.resultado = saDuJoErR;
        this.modulosX = saDuJoErModulosX;
        this.modulosY = saDuJoErModulosY;
        this.vistaAtras = saDuJoErVistaAtras;
        this.resaltado = null;
        saDuJoErDibujar();
    }

    public void saDuJoErSetAlPasarEncima(Consumer<SaDuJoErGabinete> saDuJoErAccion) {
        this.alPasarEncima = saDuJoErAccion == null ? saDuJoErG -> { } : saDuJoErAccion;
    }

    /** Modo prueba de fallas: cada clic cambia la marca del gabinete. */
    public void saDuJoErSetModoFallas(Function<SaDuJoErGabinete, SaDuJoErEstadoGabinete> saDuJoErMarcas, Consumer<SaDuJoErGabinete> saDuJoErAlHacerClic) {
        this.marcas = saDuJoErMarcas;
        this.alHacerClic = saDuJoErAlHacerClic;
        canvas.setCursor(javafx.scene.Cursor.HAND);
    }

    public void saDuJoErRedibujar() {
        saDuJoErDibujar();
    }

    /** Imagen del mapa en alta resolucion (para el PNG y el informe). */
    public WritableImage saDuJoErImagen(int saDuJoErAncho, int saDuJoErAlto) {
        Canvas saDuJoErC = new Canvas(saDuJoErAncho, saDuJoErAlto);
        SaDuJoErGabinete saDuJoErAntes = resaltado;
        resaltado = null;
        saDuJoErPintar(saDuJoErC.getGraphicsContext2D(), saDuJoErAncho, saDuJoErAlto);
        resaltado = saDuJoErAntes;
        saDuJoErDibujar();
        SnapshotParameters saDuJoErSp = new SnapshotParameters();
        saDuJoErSp.setFill(FONDO);
        return saDuJoErC.snapshot(saDuJoErSp, null);
    }

    @Override
    protected void layoutChildren() {
        double saDuJoErW = getWidth();
        double saDuJoErH = getHeight();
        if (canvas.getWidth() != saDuJoErW || canvas.getHeight() != saDuJoErH) {
            canvas.setWidth(saDuJoErW);
            canvas.setHeight(saDuJoErH);
            saDuJoErDibujar();
        }
    }

    private void saDuJoErDibujar() {
        saDuJoErPintar(canvas.getGraphicsContext2D(), canvas.getWidth(), canvas.getHeight());
    }

    private void saDuJoErPintar(GraphicsContext saDuJoErG, double saDuJoErW, double saDuJoErH) {
        saDuJoErG.setFill(FONDO);
        saDuJoErG.fillRect(0, 0, saDuJoErW, saDuJoErH);
        if (resultado == null || saDuJoErW < 10 || saDuJoErH < 10) {
            return;
        }
        int saDuJoErCols = resultado.columnas();
        int saDuJoErFilas = resultado.filas();

        double saDuJoErMargenX = 40;
        double saDuJoErMargenArriba = 34;
        double saDuJoErMargenAbajo = 46;
        double saDuJoErProporcion = (double) resultado.gabineteMmY() / resultado.gabineteMmX();
        celdaW = Math.min((saDuJoErW - saDuJoErMargenX * 2) / saDuJoErCols, (saDuJoErH - saDuJoErMargenArriba - saDuJoErMargenAbajo) / saDuJoErFilas / saDuJoErProporcion);
        celdaH = celdaW * saDuJoErProporcion;
        ox = (saDuJoErW - celdaW * saDuJoErCols) / 2;
        oy = saDuJoErMargenArriba + (saDuJoErH - saDuJoErMargenArriba - saDuJoErMargenAbajo - celdaH * saDuJoErFilas) / 2;

        // titulo de la vista
        saDuJoErG.setTextAlign(TextAlignment.LEFT);
        saDuJoErG.setTextBaseline(VPos.TOP);
        saDuJoErG.setFont(Font.font("System", FontWeight.BOLD, 11));
        saDuJoErG.setFill(SUAVE);
        saDuJoErG.fillText(vistaAtras ? "VISTA DESDE ATRÁS (lado de los cables)" : "VISTA DE FRENTE (como en NovaLCT)", 10, 8);

        // numeros de columna y fila
        saDuJoErG.setFont(Font.font("System", 10));
        saDuJoErG.setTextAlign(TextAlignment.CENTER);
        saDuJoErG.setTextBaseline(VPos.BOTTOM);
        int saDuJoErPasoEtiqueta = Math.max(1, (int) Math.ceil(18 / celdaW));
        for (int saDuJoErC = 0; saDuJoErC < saDuJoErCols; saDuJoErC += saDuJoErPasoEtiqueta) {
            saDuJoErG.fillText(String.valueOf(saDuJoErC + 1), saDuJoErXCelda(saDuJoErC) + celdaW / 2, oy - 4);
        }
        saDuJoErG.setTextAlign(TextAlignment.RIGHT);
        saDuJoErG.setTextBaseline(VPos.CENTER);
        int saDuJoErPasoFila = Math.max(1, (int) Math.ceil(14 / celdaH));
        for (int saDuJoErF = 0; saDuJoErF < saDuJoErFilas; saDuJoErF += saDuJoErPasoFila) {
            saDuJoErG.fillText(String.valueOf(saDuJoErF + 1), ox - 6, oy + saDuJoErF * celdaH + celdaH / 2);
        }

        double saDuJoErHueco = Math.min(3, celdaW * 0.06);
        boolean saDuJoErConTexto = celdaW >= 34 && celdaH >= 22;

        // gabinetes
        for (SaDuJoErGabinete saDuJoErGab : resultado.recorrido()) {
            Color saDuJoErColor = SaDuJoErColoresPuerto.saDuJoErColor(saDuJoErGab.puerto());
            double saDuJoErX = saDuJoErXCelda(saDuJoErGab.columna()) + saDuJoErHueco;
            double saDuJoErY = oy + saDuJoErGab.fila() * celdaH + saDuJoErHueco;
            double saDuJoErCw = celdaW - saDuJoErHueco * 2;
            double saDuJoErCh = celdaH - saDuJoErHueco * 2;
            boolean saDuJoErActivo = saDuJoErGab.equals(resaltado);
            saDuJoErG.setFill(saDuJoErColor.deriveColor(0, 1, 1, saDuJoErActivo ? 0.45 : 0.18));
            saDuJoErG.fillRect(saDuJoErX, saDuJoErY, saDuJoErCw, saDuJoErCh);
            // division de modulos dentro del gabinete
            if (saDuJoErCw / modulosX > 6 && saDuJoErCh / modulosY > 6) {
                saDuJoErG.setStroke(saDuJoErColor.deriveColor(0, 1, 1, 0.22));
                saDuJoErG.setLineWidth(0.8);
                for (int saDuJoErI = 1; saDuJoErI < modulosX; saDuJoErI++) {
                    saDuJoErG.strokeLine(saDuJoErX + saDuJoErCw * saDuJoErI / modulosX, saDuJoErY, saDuJoErX + saDuJoErCw * saDuJoErI / modulosX, saDuJoErY + saDuJoErCh);
                }
                for (int saDuJoErI = 1; saDuJoErI < modulosY; saDuJoErI++) {
                    saDuJoErG.strokeLine(saDuJoErX, saDuJoErY + saDuJoErCh * saDuJoErI / modulosY, saDuJoErX + saDuJoErCw, saDuJoErY + saDuJoErCh * saDuJoErI / modulosY);
                }
            }
            saDuJoErG.setStroke(saDuJoErColor);
            saDuJoErG.setLineWidth(saDuJoErActivo ? 2.5 : 1.3);
            saDuJoErG.strokeRect(saDuJoErX, saDuJoErY, saDuJoErCw, saDuJoErCh);
        }

        // contorno de cada pieza (pantalla por piezas)
        for (int saDuJoErI = 0; saDuJoErI < piezas.size(); saDuJoErI++) {
            SaDuJoErPieza saDuJoErPz = piezas.get(saDuJoErI);
            if (saDuJoErPz.getAncho() < 1 || saDuJoErPz.getAlto() < 1) {
                continue;
            }
            double saDuJoErX1 = Math.min(saDuJoErXCelda(saDuJoErPz.getColumna()), saDuJoErXCelda(saDuJoErPz.getColumna() + saDuJoErPz.getAncho() - 1));
            double saDuJoErY1 = oy + saDuJoErPz.getFila() * celdaH;
            saDuJoErG.setStroke(Color.web("#ffffff", 0.75));
            saDuJoErG.setLineWidth(1.5);
            saDuJoErG.setLineDashes(6, 4);
            saDuJoErG.strokeRect(saDuJoErX1 - 1, saDuJoErY1 - 1, saDuJoErPz.getAncho() * celdaW + 2, saDuJoErPz.getAlto() * celdaH + 2);
            saDuJoErG.setLineDashes((double[]) null);
        }

        // cables: flecha de cada gabinete al siguiente del mismo puerto
        saDuJoErG.setLineCap(StrokeLineCap.ROUND);
        SaDuJoErGabinete saDuJoErAnterior = null;
        for (SaDuJoErGabinete saDuJoErGab : resultado.recorrido()) {
            if (saDuJoErAnterior != null && saDuJoErAnterior.puerto() == saDuJoErGab.puerto()) {
                Color saDuJoErColor = SaDuJoErColoresPuerto.saDuJoErColor(saDuJoErGab.puerto());
                double[] saDuJoErA = saDuJoErCentro(saDuJoErAnterior);
                double[] saDuJoErB = saDuJoErCentro(saDuJoErGab);
                saDuJoErG.setStroke(saDuJoErColor);
                saDuJoErG.setLineWidth(Math.max(1.5, Math.min(3, celdaW / 20)));
                saDuJoErG.strokeLine(saDuJoErA[0], saDuJoErA[1], saDuJoErB[0], saDuJoErB[1]);
                saDuJoErFlecha(saDuJoErG, saDuJoErA, saDuJoErB, saDuJoErColor);
            }
            saDuJoErAnterior = saDuJoErGab;
        }

        // etiquetas encima de los cables, con fondo para que se lean
        if (saDuJoErConTexto) {
            Font saDuJoErFuente = Font.font("System", FontWeight.BOLD, Math.max(9, Math.min(12, celdaW / 5.5)));
            saDuJoErG.setFont(saDuJoErFuente);
            saDuJoErG.setTextAlign(TextAlignment.CENTER);
            saDuJoErG.setTextBaseline(VPos.TOP);
            Text saDuJoErMedidor = new Text();
            saDuJoErMedidor.setFont(saDuJoErFuente);
            for (SaDuJoErGabinete saDuJoErGab : resultado.recorrido()) {
                saDuJoErMedidor.setText(saDuJoErGab.saDuJoErEtiqueta());
                double saDuJoErTw = saDuJoErMedidor.getLayoutBounds().getWidth() + 8;
                double saDuJoErTh = saDuJoErMedidor.getLayoutBounds().getHeight() + 2;
                double saDuJoErCx = saDuJoErXCelda(saDuJoErGab.columna()) + celdaW / 2;
                double saDuJoErTy = oy + saDuJoErGab.fila() * celdaH + saDuJoErHueco + 3;
                saDuJoErG.setFill(Color.web("#0a0d11", 0.85));
                saDuJoErG.fillRoundRect(saDuJoErCx - saDuJoErTw / 2, saDuJoErTy - 1, saDuJoErTw, saDuJoErTh, 6, 6);
                saDuJoErG.setFill(TEXTO);
                saDuJoErG.fillText(saDuJoErGab.saDuJoErEtiqueta(), saDuJoErCx, saDuJoErTy);
            }
        }

        // nombre de cada pieza, abajo de su contorno
        if (!piezas.isEmpty()) {
            saDuJoErG.setFont(Font.font("System", FontWeight.BOLD, 11));
            saDuJoErG.setTextAlign(TextAlignment.CENTER);
            saDuJoErG.setTextBaseline(VPos.TOP);
            for (int saDuJoErI = 0; saDuJoErI < piezas.size(); saDuJoErI++) {
                SaDuJoErPieza saDuJoErPz = piezas.get(saDuJoErI);
                if (saDuJoErPz.getAncho() < 1 || saDuJoErPz.getAlto() < 1) {
                    continue;
                }
                double saDuJoErX1 = Math.min(saDuJoErXCelda(saDuJoErPz.getColumna()), saDuJoErXCelda(saDuJoErPz.getColumna() + saDuJoErPz.getAncho() - 1));
                double saDuJoErXc = saDuJoErX1 + saDuJoErPz.getAncho() * celdaW / 2;
                double saDuJoErYb = oy + (saDuJoErPz.getFila() + saDuJoErPz.getAlto()) * celdaH + 4;
                String saDuJoErT = (saDuJoErI + 1) + ". " + saDuJoErPz.getNombre();
                double saDuJoErTw = saDuJoErT.length() * 7 + 10;
                saDuJoErG.setFill(Color.web("#ffffff", 0.9));
                saDuJoErG.fillRoundRect(saDuJoErXc - saDuJoErTw / 2, saDuJoErYb, saDuJoErTw, 16, 8, 8);
                saDuJoErG.setFill(Color.web("#0a0d11"));
                saDuJoErG.fillText(saDuJoErT, saDuJoErXc, saDuJoErYb + 1);
            }
        }

        // marcas de la prueba de fallas
        if (marcas != null) {
            for (SaDuJoErGabinete saDuJoErGab : resultado.recorrido()) {
                SaDuJoErEstadoGabinete saDuJoErM = marcas.apply(saDuJoErGab);
                if (saDuJoErM == SaDuJoErEstadoGabinete.BIEN) {
                    continue;
                }
                double saDuJoErX = saDuJoErXCelda(saDuJoErGab.columna()) + saDuJoErHueco;
                double saDuJoErY = oy + saDuJoErGab.fila() * celdaH + saDuJoErHueco;
                double saDuJoErCw = celdaW - saDuJoErHueco * 2;
                double saDuJoErCh = celdaH - saDuJoErHueco * 2;
                if (saDuJoErM == SaDuJoErEstadoGabinete.APAGADO) {
                    saDuJoErG.setFill(Color.web("#000000", 0.82));
                    saDuJoErG.fillRect(saDuJoErX, saDuJoErY, saDuJoErCw, saDuJoErCh);
                    saDuJoErG.setStroke(Color.web("#f85149"));
                    saDuJoErG.setLineWidth(3);
                    saDuJoErG.strokeLine(saDuJoErX + saDuJoErCw * 0.2, saDuJoErY + saDuJoErCh * 0.2, saDuJoErX + saDuJoErCw * 0.8, saDuJoErY + saDuJoErCh * 0.8);
                    saDuJoErG.strokeLine(saDuJoErX + saDuJoErCw * 0.8, saDuJoErY + saDuJoErCh * 0.2, saDuJoErX + saDuJoErCw * 0.2, saDuJoErY + saDuJoErCh * 0.8);
                } else {
                    saDuJoErG.setStroke(Color.web("#ff4fd8"));
                    saDuJoErG.setLineWidth(2);
                    for (double saDuJoErD = -saDuJoErCh; saDuJoErD < saDuJoErCw; saDuJoErD += 9) {
                        double saDuJoErX1 = saDuJoErX + Math.max(0, saDuJoErD);
                        double saDuJoErY1 = saDuJoErY + Math.max(0, -saDuJoErD);
                        double saDuJoErLen = Math.min(saDuJoErCw - Math.max(0, saDuJoErD), saDuJoErCh - Math.max(0, -saDuJoErD));
                        saDuJoErG.strokeLine(saDuJoErX1, saDuJoErY1, saDuJoErX1 + saDuJoErLen, saDuJoErY1 + saDuJoErLen);
                    }
                }
                saDuJoErG.setStroke(Color.web("#f85149"));
                saDuJoErG.setLineWidth(2.5);
                saDuJoErG.strokeRect(saDuJoErX, saDuJoErY, saDuJoErCw, saDuJoErCh);
            }
        }

        // entrada de cada puerto: cable que viene desde la emisora
        saDuJoErG.setFont(Font.font("System", FontWeight.BOLD, 11));
        for (SaDuJoErGabinete saDuJoErGab : resultado.recorrido()) {
            if (saDuJoErGab.orden() != 1) {
                continue;
            }
            Color saDuJoErColor = SaDuJoErColoresPuerto.saDuJoErColor(saDuJoErGab.puerto());
            double[] saDuJoErC = saDuJoErCentro(saDuJoErGab);
            boolean saDuJoErAbajo = saDuJoErGab.fila() >= saDuJoErFilas / 2.0 - 0.01;
            double saDuJoErBorde = saDuJoErAbajo ? oy + saDuJoErFilas * celdaH + (piezas.isEmpty() ? 18 : 30) : oy - 18;
            saDuJoErG.setStroke(saDuJoErColor);
            saDuJoErG.setLineWidth(2.5);
            saDuJoErG.setLineDashes(5, 4);
            saDuJoErG.strokeLine(saDuJoErC[0], saDuJoErC[1], saDuJoErC[0], saDuJoErBorde);
            saDuJoErG.setLineDashes((double[]) null);
            double saDuJoErRadio = Math.max(4, Math.min(7, celdaW / 8));
            saDuJoErG.setFill(Color.WHITE);
            saDuJoErG.fillOval(saDuJoErC[0] - saDuJoErRadio, saDuJoErC[1] - saDuJoErRadio, saDuJoErRadio * 2, saDuJoErRadio * 2);
            saDuJoErG.setFill(saDuJoErColor);
            saDuJoErG.setTextAlign(TextAlignment.CENTER);
            saDuJoErG.setTextBaseline(saDuJoErAbajo ? VPos.TOP : VPos.BOTTOM);
            saDuJoErG.fillText("Puerto " + saDuJoErGab.puerto(), saDuJoErC[0], saDuJoErAbajo ? saDuJoErBorde + 2 : saDuJoErBorde - 2);
        }
    }

    private double saDuJoErXCelda(int saDuJoErColumna) {
        int saDuJoErC = vistaAtras ? resultado.columnas() - 1 - saDuJoErColumna : saDuJoErColumna;
        return ox + saDuJoErC * celdaW;
    }

    private double[] saDuJoErCentro(SaDuJoErGabinete saDuJoErG) {
        return new double[]{saDuJoErXCelda(saDuJoErG.columna()) + celdaW / 2, oy + saDuJoErG.fila() * celdaH + celdaH / 2 + Math.min(6, celdaH * 0.12)};
    }

    private void saDuJoErFlecha(GraphicsContext saDuJoErG, double[] saDuJoErA, double[] saDuJoErB, Color saDuJoErColor) {
        double saDuJoErAng = Math.atan2(saDuJoErB[1] - saDuJoErA[1], saDuJoErB[0] - saDuJoErA[0]);
        double saDuJoErMx = (saDuJoErA[0] + saDuJoErB[0]) / 2;
        double saDuJoErMy = (saDuJoErA[1] + saDuJoErB[1]) / 2;
        double saDuJoErT = Math.max(5, Math.min(9, celdaW / 7));
        saDuJoErG.setFill(saDuJoErColor);
        saDuJoErG.fillPolygon(
                new double[]{saDuJoErMx + saDuJoErT * Math.cos(saDuJoErAng), saDuJoErMx + saDuJoErT * Math.cos(saDuJoErAng + 2.5), saDuJoErMx + saDuJoErT * Math.cos(saDuJoErAng - 2.5)},
                new double[]{saDuJoErMy + saDuJoErT * Math.sin(saDuJoErAng), saDuJoErMy + saDuJoErT * Math.sin(saDuJoErAng + 2.5), saDuJoErMy + saDuJoErT * Math.sin(saDuJoErAng - 2.5)},
                3);
    }

    private SaDuJoErGabinete saDuJoErBuscar(double saDuJoErX, double saDuJoErY) {
        if (resultado == null || celdaW <= 0) {
            return null;
        }
        int saDuJoErCVista = (int) Math.floor((saDuJoErX - ox) / celdaW);
        int saDuJoErFila = (int) Math.floor((saDuJoErY - oy) / celdaH);
        if (saDuJoErCVista < 0 || saDuJoErFila < 0 || saDuJoErCVista >= resultado.columnas() || saDuJoErFila >= resultado.filas()) {
            return null;
        }
        int saDuJoErCol = vistaAtras ? resultado.columnas() - 1 - saDuJoErCVista : saDuJoErCVista;
        return resultado.recorrido().stream()
                .filter(saDuJoErG -> saDuJoErG.columna() == saDuJoErCol && saDuJoErG.fila() == saDuJoErFila)
                .findFirst().orElse(null);
    }
}
