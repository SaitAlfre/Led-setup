package com.ejemplo.pantallasled.ui;

import com.ejemplo.pantallasled.model.*;
import com.ejemplo.pantallasled.service.SaDuJoErRecorridoCableado;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.VPos;
import javafx.scene.Cursor;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.*;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;
import org.kordamp.ikonli.feather.Feather;
import org.kordamp.ikonli.javafx.FontIcon;

import java.util.List;
import java.util.function.Supplier;

/**
 * Editor de pantallas armadas por piezas (pantalla general, lingotes, brazos de una V o W, escalones).
 *
 * <p>Cada pieza es un rectangulo de gabinetes en una cuadricula comun, vista de FRENTE como en NovaLCT.
 * El tecnico dice tres cosas que la app no puede adivinar: donde esta cada pieza, por que esquina
 * entra el cable y en que orden pasa el cable de una pieza a otra (el orden de la lista).
 * Con eso la app sabe donde sube y donde baja el cable y donde conviene cortar entre puertos.
 *
 * <p>Raton: arrastrar en vacio dibuja una pieza nueva; arrastrar una pieza la mueve;
 * clic derecho en una pieza cambia la esquina por donde entra el cable.
 */
public class SaDuJoErEditorPiezas extends HBox {

    private static final Color FONDO = Color.web("#0a0d11");
    private static final Color REJILLA = Color.web("#ffffff", 0.06);
    private static final Color TEXTO = Color.web("#e6edf3");
    private static final Color SUAVE = Color.web("#8b98a5");

    private final ObservableList<SaDuJoErPieza> piezas = FXCollections.observableArrayList();
    private final Canvas canvas = new Canvas();
    private final ListView<SaDuJoErPieza> lista = new ListView<>(piezas);
    private final TextField txtNombre = new TextField();
    private final Spinner<Integer> spCol = new Spinner<>();
    private final Spinner<Integer> spFila = new Spinner<>();
    private final Spinner<Integer> spAncho = new Spinner<>();
    private final Spinner<Integer> spAlto = new Spinner<>();
    private final ComboBox<SaDuJoErEsquina> cbEntrada = new ComboBox<>();
    private final ComboBox<SaDuJoErSentidoCableado> cbSentido = new ComboBox<>();
    private final VBox formulario = new VBox(6);
    private final Label lblAyuda = new Label();

    private Runnable alCambiar = () -> { };
    private Supplier<SaDuJoErPieza> piezaBase = () -> SaDuJoErPieza.builder().nombre("Main").ancho(4).alto(3)
            .entrada(SaDuJoErEsquina.ABAJO_IZQUIERDA).sentido(SaDuJoErSentidoCableado.HORIZONTAL).build();
    private SaDuJoErResultadoPantalla resultado;
    private double proporcion = 1;
    private boolean llenando;

    // geometria del ultimo dibujo y estado del raton
    private double ox, oy, celdaW, celdaH;
    private int colsVista, filasVista;
    private int arrastrando = -1;
    private int agarreX, agarreY;
    private int[] dibujo; // col0, fila0, col1, fila1 mientras se dibuja una pieza nueva

    public SaDuJoErEditorPiezas() {
        setSpacing(12);
        getStyleClass().add("editor-piezas");

        // ---------------- zona de dibujo
        Pane saDuJoErLienzo = new Pane(canvas) {
            @Override
            protected void layoutChildren() {
                if (canvas.getWidth() != getWidth() || canvas.getHeight() != getHeight()) {
                    canvas.setWidth(getWidth());
                    canvas.setHeight(getHeight());
                    saDuJoErDibujar();
                }
            }
        };
        saDuJoErLienzo.setMinSize(300, 220);
        saDuJoErLienzo.getStyleClass().add("mapa-cableado");
        VBox.setVgrow(saDuJoErLienzo, Priority.ALWAYS);
        canvas.setOnMousePressed(this::saDuJoErAlPresionar);
        canvas.setOnMouseDragged(this::saDuJoErAlArrastrar);
        canvas.setOnMouseReleased(this::saDuJoErAlSoltar);
        canvas.setOnMouseMoved(saDuJoErE -> canvas.setCursor(saDuJoErIndiceEn(saDuJoErE.getX(), saDuJoErE.getY()) >= 0 ? Cursor.MOVE : Cursor.CROSSHAIR));

        Label saDuJoErTitulo = new Label("Forma de la pantalla");
        saDuJoErTitulo.getStyleClass().add("titulo-seccion");
        lblAyuda.setWrapText(true);
        lblAyuda.getStyleClass().add("texto-suave");

        FlowPane saDuJoErPlantillas = new FlowPane(8, 6,
                saDuJoErBoton("Pantalla + 2 lingotes", Feather.COLUMNS, this::saDuJoErPlantillaLingotes,
                        "Como el dibujo: PC → lingote derecho (sube) → pantalla general (zigzag) → lingote izquierdo (baja)"),
                saDuJoErBoton("Agregar pantalla", Feather.SQUARE, () -> saDuJoErAgregar("Pantalla", 4, 3, SaDuJoErEsquina.ABAJO_IZQUIERDA, SaDuJoErSentidoCableado.HORIZONTAL), null),
                saDuJoErBoton("Agregar lingote", Feather.SIDEBAR, () -> saDuJoErAgregar("Lingote", 1, 5, SaDuJoErEsquina.ABAJO_IZQUIERDA, SaDuJoErSentidoCableado.VERTICAL), null),
                saDuJoErBoton("Escalera", Feather.BAR_CHART_2, this::saDuJoErPlantillaEscalera, "Pirámide de escalones (como la forma irregular de NovaLCT)"),
                saDuJoErBoton("Volver a rectangular", Feather.MAXIMIZE, this::saDuJoErQuitarTodo, "Una sola pantalla rectangular, sin piezas"));
        VBox saDuJoErIzquierda = new VBox(8, saDuJoErTitulo, lblAyuda, saDuJoErPlantillas, saDuJoErLienzo);
        saDuJoErIzquierda.getStyleClass().add("tarjeta");
        HBox.setHgrow(saDuJoErIzquierda, Priority.ALWAYS);

        // ---------------- lista (orden del cable) y formulario
        lista.setPrefHeight(170);
        lista.setCellFactory(saDuJoErL -> new ListCell<>() {
            @Override
            protected void updateItem(SaDuJoErPieza saDuJoErP, boolean saDuJoErVacio) {
                super.updateItem(saDuJoErP, saDuJoErVacio);
                if (saDuJoErVacio || saDuJoErP == null) {
                    setText(null);
                    setGraphic(null);
                    return;
                }
                int saDuJoErI = getIndex();
                Rectangle saDuJoErR = new Rectangle(10, 10, saDuJoErColor(saDuJoErI));
                saDuJoErR.setArcWidth(3);
                saDuJoErR.setArcHeight(3);
                setGraphic(saDuJoErR);
                SaDuJoErEsquina saDuJoErE = saDuJoErP.getEntrada();
                setText((saDuJoErI + 1) + ". " + saDuJoErP.getNombre() + "   " + saDuJoErP.getAncho() + "x" + saDuJoErP.getAlto() + "  ·  entra "
                        + (saDuJoErE == null ? "?" : (saDuJoErE.saDuJoErEsAbajo() ? "abajo " : "arriba ") + (saDuJoErE.saDuJoErEsIzquierda() ? "izq." : "der.")));
            }
        });
        lista.getSelectionModel().selectedIndexProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErB) -> saDuJoErLlenarFormulario());

        HBox saDuJoErBotonesOrden = new HBox(6,
                saDuJoErBotonIcono(Feather.ARROW_UP, "El cable pasa antes por esta pieza", () -> saDuJoErMover(-1)),
                saDuJoErBotonIcono(Feather.ARROW_DOWN, "El cable pasa después por esta pieza", () -> saDuJoErMover(1)),
                saDuJoErBotonIcono(Feather.COPY, "Duplicar la pieza", this::saDuJoErDuplicar),
                saDuJoErBotonIcono(Feather.TRASH_2, "Eliminar la pieza", this::saDuJoErEliminar));

        SaDuJoErSpinners.saDuJoErEntero(spCol, 0, 60, 0);
        SaDuJoErSpinners.saDuJoErEntero(spFila, 0, 40, 0);
        SaDuJoErSpinners.saDuJoErEntero(spAncho, 1, 60, 1);
        SaDuJoErSpinners.saDuJoErEntero(spAlto, 1, 40, 1);
        cbEntrada.getItems().setAll(SaDuJoErEsquina.values());
        cbSentido.getItems().setAll(SaDuJoErSentidoCableado.values());
        for (Control saDuJoErC : List.of(spCol, spFila, spAncho, spAlto, cbEntrada, cbSentido, txtNombre)) {
            saDuJoErC.setMaxWidth(Double.MAX_VALUE);
        }
        txtNombre.textProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErB) -> saDuJoErAplicarFormulario());
        for (Spinner<Integer> saDuJoErS : List.of(spCol, spFila, spAncho, spAlto)) {
            saDuJoErS.getEditor().textProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErB) -> saDuJoErAplicarFormulario());
            saDuJoErS.valueProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErB) -> saDuJoErAplicarFormulario());
        }
        cbEntrada.valueProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErB) -> saDuJoErAplicarFormulario());
        cbSentido.valueProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErB) -> saDuJoErAplicarFormulario());

        GridPane saDuJoErPos = new GridPane();
        saDuJoErPos.setHgap(8);
        saDuJoErPos.setVgap(2);
        ColumnConstraints saDuJoErMitad = new ColumnConstraints();
        saDuJoErMitad.setPercentWidth(50);
        saDuJoErPos.getColumnConstraints().addAll(saDuJoErMitad, saDuJoErMitad);
        saDuJoErPos.add(saDuJoErMini("Columna (desde la izq.)"), 0, 0);
        saDuJoErPos.add(saDuJoErMini("Fila (desde arriba)"), 1, 0);
        saDuJoErPos.add(spCol, 0, 1);
        saDuJoErPos.add(spFila, 1, 1);
        saDuJoErPos.add(saDuJoErMini("Ancho (gabinetes)"), 0, 2);
        saDuJoErPos.add(saDuJoErMini("Alto (gabinetes)"), 1, 2);
        saDuJoErPos.add(spAncho, 0, 3);
        saDuJoErPos.add(spAlto, 1, 3);

        formulario.getChildren().addAll(saDuJoErEtiqueta("Nombre (así se llamará el slice en Resolume)"), txtNombre, saDuJoErPos,
                saDuJoErEtiqueta("Esquina por donde entra el cable (de frente)"), cbEntrada,
                saDuJoErEtiqueta("Zigzag dentro de la pieza"), cbSentido);

        Label saDuJoErTituloLista = new Label("Orden del cable");
        saDuJoErTituloLista.getStyleClass().add("titulo-seccion");
        Label saDuJoErAyudaLista = new Label("De arriba hacia abajo: la primera pieza recibe el cable de la emisora.");
        saDuJoErAyudaLista.setWrapText(true);
        saDuJoErAyudaLista.getStyleClass().add("texto-suave");
        VBox saDuJoErDerecha = new VBox(8, saDuJoErTituloLista, saDuJoErAyudaLista, lista, saDuJoErBotonesOrden, new Separator(), formulario);
        saDuJoErDerecha.getStyleClass().addAll("tarjeta", "columna-revision");
        saDuJoErDerecha.setPrefWidth(320);
        saDuJoErDerecha.setMinWidth(300);
        ScrollPane saDuJoErScroll = new ScrollPane(saDuJoErDerecha);
        saDuJoErScroll.setFitToWidth(true);
        saDuJoErScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        saDuJoErScroll.getStyleClass().add("transparente");
        saDuJoErScroll.setMinWidth(320);

        getChildren().addAll(saDuJoErIzquierda, saDuJoErScroll);
        setPadding(new Insets(0));
        saDuJoErLlenarFormulario();
    }

    // ------------------------------------------------------------ API para el diseñador

    public void saDuJoErSetAlCambiar(Runnable saDuJoErAccion) {
        this.alCambiar = saDuJoErAccion == null ? () -> { } : saDuJoErAccion;
    }

    /** Pieza que representa la pantalla rectangular actual (para las plantillas). */
    public void saDuJoErSetPiezaBase(Supplier<SaDuJoErPieza> saDuJoErBase) {
        this.piezaBase = saDuJoErBase;
    }

    /** Carga las piezas de un proyecto sin avisar cambios. */
    public void saDuJoErSetPiezas(List<SaDuJoErPieza> saDuJoErNuevas) {
        llenando = true;
        piezas.setAll(saDuJoErNuevas == null ? List.of() : saDuJoErNuevas);
        lista.getSelectionModel().clearSelection();
        if (!piezas.isEmpty()) {
            lista.getSelectionModel().select(0);
        }
        llenando = false;
        saDuJoErLlenarFormulario();
        saDuJoErDibujar();
    }

    public List<SaDuJoErPieza> saDuJoErGetPiezas() {
        return piezas;
    }

    /** Resultado calculado: se usa para pintar cada gabinete con el color de su puerto. */
    public void saDuJoErMostrar(SaDuJoErResultadoPantalla saDuJoErR) {
        this.resultado = saDuJoErR;
        if (saDuJoErR != null && saDuJoErR.gabineteMmX() > 0) {
            proporcion = (double) saDuJoErR.gabineteMmY() / saDuJoErR.gabineteMmX();
        }
        saDuJoErActualizarAyuda();
        saDuJoErDibujar();
    }

    // ------------------------------------------------------------ acciones

    private void saDuJoErCambio() {
        lista.refresh();
        saDuJoErActualizarAyuda();
        saDuJoErDibujar();
        if (!llenando) {
            alCambiar.run();
        }
    }

    private void saDuJoErAgregar(String saDuJoErNombre, int saDuJoErAncho, int saDuJoErAlto, SaDuJoErEsquina saDuJoErEntrada, SaDuJoErSentidoCableado saDuJoErSentido) {
        int saDuJoErCol = piezas.stream().mapToInt(saDuJoErP -> saDuJoErP.getColumna() + saDuJoErP.getAncho()).max().orElse(-1) + 1;
        saDuJoErAgregar(SaDuJoErPieza.builder().nombre(saDuJoErNombreLibre(saDuJoErNombre)).columna(saDuJoErCol).fila(0).ancho(saDuJoErAncho).alto(saDuJoErAlto)
                .entrada(saDuJoErEntrada).sentido(saDuJoErSentido).build());
    }

    private void saDuJoErAgregar(SaDuJoErPieza saDuJoErP) {
        piezas.add(saDuJoErP);
        lista.getSelectionModel().select(piezas.size() - 1);
        saDuJoErCambio();
    }

    private void saDuJoErPlantillaLingotes() {
        if (!piezas.isEmpty() && !saDuJoErConfirmar("Se reemplazan las piezas actuales por la plantilla.")) {
            return;
        }
        SaDuJoErPieza saDuJoErBase = piezaBase.get();
        int saDuJoErW = Math.max(1, saDuJoErBase.getAncho());
        int saDuJoErH = Math.max(1, saDuJoErBase.getAlto());
        llenando = true;
        piezas.setAll(
                SaDuJoErPieza.builder().nombre("RI").columna(saDuJoErW + 3).fila(0).ancho(1).alto(saDuJoErH + 1)
                        .entrada(SaDuJoErEsquina.ABAJO_IZQUIERDA).sentido(SaDuJoErSentidoCableado.VERTICAL).build(),
                SaDuJoErPieza.builder().nombre("Main").columna(2).fila(0).ancho(saDuJoErW).alto(saDuJoErH)
                        .entrada(SaDuJoErEsquina.ABAJO_DERECHA).sentido(SaDuJoErSentidoCableado.HORIZONTAL).build(),
                SaDuJoErPieza.builder().nombre("LO").columna(0).fila(0).ancho(1).alto(saDuJoErH + 1)
                        .entrada(SaDuJoErEsquina.ARRIBA_IZQUIERDA).sentido(SaDuJoErSentidoCableado.VERTICAL).build());
        lista.getSelectionModel().select(1);
        llenando = false;
        saDuJoErCambio();
    }

    private void saDuJoErPlantillaEscalera() {
        if (!piezas.isEmpty() && !saDuJoErConfirmar("Se reemplazan las piezas actuales por la plantilla.")) {
            return;
        }
        // tres escalones centrados: el cable sube por la izquierda de cada escalon
        llenando = true;
        piezas.setAll(
                SaDuJoErPieza.builder().nombre("Base").columna(0).fila(4).ancho(10).alto(2)
                        .entrada(SaDuJoErEsquina.ABAJO_IZQUIERDA).sentido(SaDuJoErSentidoCableado.VERTICAL).build(),
                SaDuJoErPieza.builder().nombre("Medio").columna(2).fila(2).ancho(6).alto(2)
                        .entrada(SaDuJoErEsquina.ABAJO_DERECHA).sentido(SaDuJoErSentidoCableado.VERTICAL).build(),
                SaDuJoErPieza.builder().nombre("Punta").columna(4).fila(0).ancho(2).alto(2)
                        .entrada(SaDuJoErEsquina.ABAJO_IZQUIERDA).sentido(SaDuJoErSentidoCableado.VERTICAL).build());
        lista.getSelectionModel().select(0);
        llenando = false;
        saDuJoErCambio();
    }

    private void saDuJoErQuitarTodo() {
        if (piezas.isEmpty() || !saDuJoErConfirmar("La pantalla vuelve a ser un solo rectángulo (medida y cableado del formulario).")) {
            return;
        }
        piezas.clear();
        saDuJoErCambio();
    }

    private void saDuJoErMover(int saDuJoErDelta) {
        int saDuJoErI = lista.getSelectionModel().getSelectedIndex();
        int saDuJoErJ = saDuJoErI + saDuJoErDelta;
        if (saDuJoErI < 0 || saDuJoErJ < 0 || saDuJoErJ >= piezas.size()) {
            return;
        }
        SaDuJoErPieza saDuJoErP = piezas.remove(saDuJoErI);
        piezas.add(saDuJoErJ, saDuJoErP);
        lista.getSelectionModel().select(saDuJoErJ);
        saDuJoErCambio();
    }

    private void saDuJoErDuplicar() {
        SaDuJoErPieza saDuJoErP = saDuJoErSeleccionada();
        if (saDuJoErP != null) {
            saDuJoErAgregar(saDuJoErP.toBuilder().nombre(saDuJoErNombreLibre(saDuJoErP.getNombre()))
                    .columna(saDuJoErP.getColumna() + saDuJoErP.getAncho() + 1).build());
        }
    }

    private void saDuJoErEliminar() {
        int saDuJoErI = lista.getSelectionModel().getSelectedIndex();
        if (saDuJoErI >= 0) {
            piezas.remove(saDuJoErI);
            if (!piezas.isEmpty()) {
                lista.getSelectionModel().select(Math.min(saDuJoErI, piezas.size() - 1));
            }
            saDuJoErCambio();
        }
    }

    private SaDuJoErPieza saDuJoErSeleccionada() {
        int saDuJoErI = lista.getSelectionModel().getSelectedIndex();
        return saDuJoErI >= 0 && saDuJoErI < piezas.size() ? piezas.get(saDuJoErI) : null;
    }

    private void saDuJoErLlenarFormulario() {
        SaDuJoErPieza saDuJoErP = saDuJoErSeleccionada();
        formulario.setDisable(saDuJoErP == null);
        if (saDuJoErP == null) {
            return;
        }
        boolean saDuJoErAntes = llenando;
        llenando = true;
        txtNombre.setText(saDuJoErP.getNombre());
        spCol.getValueFactory().setValue(saDuJoErP.getColumna());
        spFila.getValueFactory().setValue(saDuJoErP.getFila());
        spAncho.getValueFactory().setValue(saDuJoErP.getAncho());
        spAlto.getValueFactory().setValue(saDuJoErP.getAlto());
        cbEntrada.setValue(saDuJoErP.getEntrada());
        cbSentido.setValue(saDuJoErP.getSentido());
        llenando = saDuJoErAntes;
        saDuJoErDibujar();
    }

    private void saDuJoErAplicarFormulario() {
        SaDuJoErPieza saDuJoErP = saDuJoErSeleccionada();
        if (llenando || saDuJoErP == null) {
            return;
        }
        String saDuJoErNombre = txtNombre.getText() == null ? "" : txtNombre.getText().trim();
        saDuJoErP.setNombre(saDuJoErNombre.isEmpty() ? "Pieza" : (saDuJoErNombre.length() > 30 ? saDuJoErNombre.substring(0, 30) : saDuJoErNombre));
        saDuJoErP.setColumna(SaDuJoErSpinners.saDuJoErLeerEntero(spCol));
        saDuJoErP.setFila(SaDuJoErSpinners.saDuJoErLeerEntero(spFila));
        saDuJoErP.setAncho(SaDuJoErSpinners.saDuJoErLeerEntero(spAncho));
        saDuJoErP.setAlto(SaDuJoErSpinners.saDuJoErLeerEntero(spAlto));
        if (cbEntrada.getValue() != null) {
            saDuJoErP.setEntrada(cbEntrada.getValue());
        }
        if (cbSentido.getValue() != null) {
            saDuJoErP.setSentido(cbSentido.getValue());
        }
        saDuJoErCambio();
    }

    private String saDuJoErNombreLibre(String saDuJoErBase) {
        String saDuJoErLimpio = saDuJoErBase.replaceAll("\\s+\\d+$", "");
        if (piezas.stream().noneMatch(saDuJoErP -> saDuJoErP.getNombre().equalsIgnoreCase(saDuJoErLimpio))) {
            return saDuJoErLimpio;
        }
        for (int saDuJoErN = 2; ; saDuJoErN++) {
            String saDuJoErNombre = saDuJoErLimpio + " " + saDuJoErN;
            if (piezas.stream().noneMatch(saDuJoErP -> saDuJoErP.getNombre().equalsIgnoreCase(saDuJoErNombre))) {
                return saDuJoErNombre;
            }
        }
    }

    private void saDuJoErActualizarAyuda() {
        if (piezas.isEmpty()) {
            lblAyuda.setText("Ahora es una pantalla rectangular normal. Si tiene lingotes, escalones o forma de V/W, "
                    + "arrastra con el ratón para dibujar cada pieza o usa una plantilla. Tú indicas dónde entra el "
                    + "cable en cada pieza y el orden; la app calcula el zigzag, los puertos y las posiciones para NovaLCT.");
        } else {
            lblAyuda.setText("Arrastra en vacío para dibujar una pieza, arrastra una pieza para moverla y haz clic "
                    + "derecho sobre ella para cambiar la esquina por donde entra el cable. Vista de frente, como en NovaLCT. "
                    + "Cada color es un puerto: así ves dónde se corta el cable.");
        }
    }

    private boolean saDuJoErConfirmar(String saDuJoErTexto) {
        Alert saDuJoErA = new Alert(Alert.AlertType.CONFIRMATION, saDuJoErTexto, ButtonType.OK, ButtonType.CANCEL);
        saDuJoErA.setHeaderText(null);
        saDuJoErA.setTitle("Piezas");
        if (getScene() != null) {
            saDuJoErA.initOwner(getScene().getWindow());
        }
        return saDuJoErA.showAndWait().filter(saDuJoErB -> saDuJoErB == ButtonType.OK).isPresent();
    }

    // ------------------------------------------------------------ raton

    private int[] saDuJoErCeldaEn(double saDuJoErX, double saDuJoErY) {
        if (celdaW <= 0) {
            return null;
        }
        int saDuJoErC = (int) Math.floor((saDuJoErX - ox) / celdaW);
        int saDuJoErF = (int) Math.floor((saDuJoErY - oy) / celdaH);
        return new int[]{Math.max(0, Math.min(colsVista - 1, saDuJoErC)), Math.max(0, Math.min(filasVista - 1, saDuJoErF))};
    }

    private int saDuJoErIndiceEn(double saDuJoErX, double saDuJoErY) {
        if (celdaW <= 0) {
            return -1;
        }
        int saDuJoErC = (int) Math.floor((saDuJoErX - ox) / celdaW);
        int saDuJoErF = (int) Math.floor((saDuJoErY - oy) / celdaH);
        // la ultima pieza de la lista esta "encima"
        for (int saDuJoErI = piezas.size() - 1; saDuJoErI >= 0; saDuJoErI--) {
            if (piezas.get(saDuJoErI).saDuJoErContiene(saDuJoErC, saDuJoErF)) {
                return saDuJoErI;
            }
        }
        return -1;
    }

    private void saDuJoErAlPresionar(MouseEvent saDuJoErE) {
        int[] saDuJoErCelda = saDuJoErCeldaEn(saDuJoErE.getX(), saDuJoErE.getY());
        if (saDuJoErCelda == null) {
            return;
        }
        int saDuJoErI = saDuJoErIndiceEn(saDuJoErE.getX(), saDuJoErE.getY());
        if (saDuJoErI >= 0) {
            lista.getSelectionModel().select(saDuJoErI);
            SaDuJoErPieza saDuJoErP = piezas.get(saDuJoErI);
            if (saDuJoErE.getButton() == MouseButton.SECONDARY) {
                SaDuJoErEsquina[] saDuJoErTodas = SaDuJoErEsquina.values();
                saDuJoErP.setEntrada(saDuJoErTodas[(saDuJoErP.getEntrada().ordinal() + 1) % saDuJoErTodas.length]);
                saDuJoErLlenarFormulario();
                saDuJoErCambio();
                return;
            }
            arrastrando = saDuJoErI;
            agarreX = saDuJoErCelda[0] - saDuJoErP.getColumna();
            agarreY = saDuJoErCelda[1] - saDuJoErP.getFila();
        } else if (saDuJoErE.getButton() == MouseButton.PRIMARY) {
            dibujo = new int[]{saDuJoErCelda[0], saDuJoErCelda[1], saDuJoErCelda[0], saDuJoErCelda[1]};
            saDuJoErDibujar();
        }
    }

    private void saDuJoErAlArrastrar(MouseEvent saDuJoErE) {
        int[] saDuJoErCelda = saDuJoErCeldaEn(saDuJoErE.getX(), saDuJoErE.getY());
        if (saDuJoErCelda == null) {
            return;
        }
        if (arrastrando >= 0 && arrastrando < piezas.size()) {
            SaDuJoErPieza saDuJoErP = piezas.get(arrastrando);
            int saDuJoErCol = Math.max(0, saDuJoErCelda[0] - agarreX);
            int saDuJoErFila = Math.max(0, saDuJoErCelda[1] - agarreY);
            if (saDuJoErCol != saDuJoErP.getColumna() || saDuJoErFila != saDuJoErP.getFila()) {
                saDuJoErP.setColumna(saDuJoErCol);
                saDuJoErP.setFila(saDuJoErFila);
                saDuJoErLlenarFormulario();
                saDuJoErCambio();
            }
        } else if (dibujo != null) {
            dibujo[2] = saDuJoErCelda[0];
            dibujo[3] = saDuJoErCelda[1];
            saDuJoErDibujar();
        }
    }

    private void saDuJoErAlSoltar(MouseEvent saDuJoErE) {
        arrastrando = -1;
        if (dibujo != null) {
            int[] saDuJoErFin = saDuJoErCeldaEn(saDuJoErE.getX(), saDuJoErE.getY());
            if (saDuJoErFin != null) {
                dibujo[2] = saDuJoErFin[0];
                dibujo[3] = saDuJoErFin[1];
            }
            int saDuJoErC0 = Math.min(dibujo[0], dibujo[2]);
            int saDuJoErF0 = Math.min(dibujo[1], dibujo[3]);
            int saDuJoErW = Math.abs(dibujo[2] - dibujo[0]) + 1;
            int saDuJoErH = Math.abs(dibujo[3] - dibujo[1]) + 1;
            dibujo = null;
            if (saDuJoErW * saDuJoErH > 1) {
                boolean saDuJoErLingote = saDuJoErW == 1 || saDuJoErH == 1;
                saDuJoErAgregar(SaDuJoErPieza.builder().nombre(saDuJoErNombreLibre(saDuJoErLingote ? "Lingote" : "Pantalla"))
                        .columna(saDuJoErC0).fila(saDuJoErF0).ancho(saDuJoErW).alto(saDuJoErH)
                        .entrada(SaDuJoErEsquina.ABAJO_IZQUIERDA)
                        .sentido(saDuJoErH > saDuJoErW ? SaDuJoErSentidoCableado.VERTICAL : SaDuJoErSentidoCableado.HORIZONTAL).build());
            } else {
                lista.getSelectionModel().clearSelection();
                saDuJoErDibujar();
            }
        }
    }

    // ------------------------------------------------------------ dibujo

    private static Color saDuJoErColor(int saDuJoErIndice) {
        return SaDuJoErColoresPuerto.saDuJoErColor(saDuJoErIndice + 1);
    }

    private void saDuJoErDibujar() {
        GraphicsContext saDuJoErG = canvas.getGraphicsContext2D();
        double saDuJoErW = canvas.getWidth();
        double saDuJoErH = canvas.getHeight();
        saDuJoErG.setFill(FONDO);
        saDuJoErG.fillRect(0, 0, saDuJoErW, saDuJoErH);
        if (saDuJoErW < 20 || saDuJoErH < 20) {
            return;
        }
        int saDuJoErMaxCol = piezas.stream().mapToInt(saDuJoErP -> saDuJoErP.getColumna() + saDuJoErP.getAncho()).max().orElse(0);
        int saDuJoErMaxFila = piezas.stream().mapToInt(saDuJoErP -> saDuJoErP.getFila() + saDuJoErP.getAlto()).max().orElse(0);
        colsVista = Math.max(14, saDuJoErMaxCol + 3);
        filasVista = Math.max(7, saDuJoErMaxFila + 2);

        double saDuJoErMargen = 26;
        double saDuJoErMargenAbajo = 40;
        celdaW = Math.min((saDuJoErW - saDuJoErMargen * 2) / colsVista, (saDuJoErH - saDuJoErMargen - saDuJoErMargenAbajo) / filasVista / proporcion);
        celdaH = celdaW * proporcion;
        ox = (saDuJoErW - celdaW * colsVista) / 2;
        oy = saDuJoErMargen;

        // cuadricula
        saDuJoErG.setStroke(REJILLA);
        saDuJoErG.setLineWidth(1);
        for (int saDuJoErC = 0; saDuJoErC <= colsVista; saDuJoErC++) {
            saDuJoErG.strokeLine(ox + saDuJoErC * celdaW, oy, ox + saDuJoErC * celdaW, oy + filasVista * celdaH);
        }
        for (int saDuJoErF = 0; saDuJoErF <= filasVista; saDuJoErF++) {
            saDuJoErG.strokeLine(ox, oy + saDuJoErF * celdaH, ox + colsVista * celdaW, oy + saDuJoErF * celdaH);
        }
        saDuJoErG.setFill(SUAVE);
        saDuJoErG.setFont(Font.font("System", 9));
        saDuJoErG.setTextAlign(TextAlignment.CENTER);
        saDuJoErG.setTextBaseline(VPos.BOTTOM);
        int saDuJoErPaso = Math.max(1, (int) Math.ceil(16 / celdaW));
        for (int saDuJoErC = 0; saDuJoErC < colsVista; saDuJoErC += saDuJoErPaso) {
            saDuJoErG.fillText(String.valueOf(saDuJoErC + 1), ox + saDuJoErC * celdaW + celdaW / 2, oy - 3);
        }
        saDuJoErG.setTextAlign(TextAlignment.LEFT);
        saDuJoErG.setTextBaseline(VPos.TOP);
        saDuJoErG.setFont(Font.font("System", FontWeight.BOLD, 10));
        saDuJoErG.fillText("VISTA DE FRENTE", 6, 4);

        if (piezas.isEmpty()) {
            saDuJoErG.setFill(SUAVE);
            saDuJoErG.setFont(Font.font("System", 13));
            saDuJoErG.setTextAlign(TextAlignment.CENTER);
            saDuJoErG.setTextBaseline(VPos.CENTER);
            saDuJoErG.fillText("Pantalla rectangular. Arrastra aquí para dibujar la primera pieza\n"
                    + "o elige una plantilla (por ejemplo, Pantalla + 2 lingotes).", saDuJoErW / 2, oy + filasVista * celdaH / 2);
            saDuJoErDibujarNuevo(saDuJoErG);
            return;
        }

        // gabinetes con el color del puerto que los lleva (sale del calculo real)
        double saDuJoErHueco = Math.min(2, celdaW * 0.05);
        if (resultado != null) {
            for (SaDuJoErGabinete saDuJoErGab : resultado.recorrido()) {
                if (saDuJoErGab.columna() >= colsVista || saDuJoErGab.fila() >= filasVista) {
                    continue;
                }
                Color saDuJoErC = SaDuJoErColoresPuerto.saDuJoErColor(saDuJoErGab.puerto());
                double saDuJoErX = ox + saDuJoErGab.columna() * celdaW + saDuJoErHueco;
                double saDuJoErY = oy + saDuJoErGab.fila() * celdaH + saDuJoErHueco;
                saDuJoErG.setFill(saDuJoErC.deriveColor(0, 1, 1, 0.22));
                saDuJoErG.fillRect(saDuJoErX, saDuJoErY, celdaW - saDuJoErHueco * 2, celdaH - saDuJoErHueco * 2);
                saDuJoErG.setStroke(saDuJoErC.deriveColor(0, 1, 1, 0.55));
                saDuJoErG.setLineWidth(1);
                saDuJoErG.strokeRect(saDuJoErX, saDuJoErY, celdaW - saDuJoErHueco * 2, celdaH - saDuJoErHueco * 2);
            }
            // camino del cable dentro de cada puerto
            saDuJoErG.setLineCap(StrokeLineCap.ROUND);
            SaDuJoErGabinete saDuJoErAnt = null;
            for (SaDuJoErGabinete saDuJoErGab : resultado.recorrido()) {
                if (saDuJoErAnt != null && saDuJoErAnt.puerto() == saDuJoErGab.puerto()) {
                    saDuJoErG.setStroke(SaDuJoErColoresPuerto.saDuJoErColor(saDuJoErGab.puerto()));
                    saDuJoErG.setLineWidth(Math.max(1.2, Math.min(2.5, celdaW / 18)));
                    saDuJoErG.strokeLine(saDuJoErCx(saDuJoErAnt.columna()), saDuJoErCy(saDuJoErAnt.fila()), saDuJoErCx(saDuJoErGab.columna()), saDuJoErCy(saDuJoErGab.fila()));
                }
                saDuJoErAnt = saDuJoErGab;
            }
        }

        // contorno, nombre y orden de cada pieza
        int saDuJoErSel = lista.getSelectionModel().getSelectedIndex();
        for (int saDuJoErI = 0; saDuJoErI < piezas.size(); saDuJoErI++) {
            SaDuJoErPieza saDuJoErP = piezas.get(saDuJoErI);
            double saDuJoErX = ox + saDuJoErP.getColumna() * celdaW;
            double saDuJoErY = oy + saDuJoErP.getFila() * celdaH;
            double saDuJoErPw = saDuJoErP.getAncho() * celdaW;
            double saDuJoErPh = saDuJoErP.getAlto() * celdaH;
            saDuJoErG.setStroke(saDuJoErI == saDuJoErSel ? Color.WHITE : saDuJoErColor(saDuJoErI).deriveColor(0, 0.4, 1.4, 0.9));
            saDuJoErG.setLineWidth(saDuJoErI == saDuJoErSel ? 2.5 : 1.5);
            if (saDuJoErI != saDuJoErSel) {
                saDuJoErG.setLineDashes(6, 4);
            }
            saDuJoErG.strokeRect(saDuJoErX, saDuJoErY, saDuJoErPw, saDuJoErPh);
            saDuJoErG.setLineDashes((double[]) null);

            String saDuJoErTexto = (saDuJoErI + 1) + ". " + saDuJoErP.getNombre();
            saDuJoErG.setFont(Font.font("System", FontWeight.BOLD, Math.max(10, Math.min(13, celdaW / 3))));
            saDuJoErG.setTextAlign(TextAlignment.LEFT);
            saDuJoErG.setTextBaseline(VPos.TOP);
            double saDuJoErTw = saDuJoErTexto.length() * 7.2 + 8;
            saDuJoErG.setFill(Color.web("#0a0d11", 0.85));
            saDuJoErG.fillRoundRect(saDuJoErX + 3, saDuJoErY + 3, saDuJoErTw, 17, 6, 6);
            saDuJoErG.setFill(TEXTO);
            saDuJoErG.fillText(saDuJoErTexto, saDuJoErX + 7, saDuJoErY + 4);
        }

        // de una pieza a la siguiente: linea punteada blanca (cable entre piezas)
        int[] saDuJoErSalidaAnterior = null;
        for (int saDuJoErI = 0; saDuJoErI < piezas.size(); saDuJoErI++) {
            SaDuJoErPieza saDuJoErP = piezas.get(saDuJoErI);
            if (saDuJoErP.getAncho() < 1 || saDuJoErP.getAlto() < 1 || saDuJoErP.getEntrada() == null || saDuJoErP.getSentido() == null) {
                continue;
            }
            List<SaDuJoErGabinete> saDuJoErLocal = SaDuJoErRecorridoCableado.saDuJoErCalcular(saDuJoErP.getAncho(), saDuJoErP.getAlto(), 1, 1,
                    saDuJoErP.getSentido(), saDuJoErP.getEntrada(), Integer.MAX_VALUE);
            SaDuJoErGabinete saDuJoErPrimero = saDuJoErLocal.get(0);
            SaDuJoErGabinete saDuJoErUltimo = saDuJoErLocal.get(saDuJoErLocal.size() - 1);
            int[] saDuJoErEntrada = {saDuJoErP.getColumna() + saDuJoErPrimero.columna(), saDuJoErP.getFila() + saDuJoErPrimero.fila()};
            double saDuJoErEx = saDuJoErCx(saDuJoErEntrada[0]);
            double saDuJoErEy = saDuJoErCy(saDuJoErEntrada[1]);
            if (saDuJoErSalidaAnterior == null) {
                // cable desde la emisora (PC / procesador)
                boolean saDuJoErAbajo = saDuJoErP.getEntrada().saDuJoErEsAbajo();
                double saDuJoErBorde = saDuJoErAbajo ? oy + filasVista * celdaH + 14 : oy - 14;
                saDuJoErG.setStroke(Color.WHITE);
                saDuJoErG.setLineWidth(2);
                saDuJoErG.setLineDashes(5, 4);
                saDuJoErG.strokeLine(saDuJoErEx, saDuJoErEy, saDuJoErEx, saDuJoErBorde);
                saDuJoErG.setLineDashes((double[]) null);
                saDuJoErG.setFill(Color.WHITE);
                saDuJoErG.setFont(Font.font("System", FontWeight.BOLD, 11));
                saDuJoErG.setTextAlign(TextAlignment.CENTER);
                saDuJoErG.setTextBaseline(saDuJoErAbajo ? VPos.TOP : VPos.BOTTOM);
                saDuJoErG.fillText("Emisora", saDuJoErEx, saDuJoErAbajo ? saDuJoErBorde + 1 : saDuJoErBorde - 1);
            } else {
                double saDuJoErSx = saDuJoErCx(saDuJoErSalidaAnterior[0]);
                double saDuJoErSy = saDuJoErCy(saDuJoErSalidaAnterior[1]);
                saDuJoErG.setStroke(Color.WHITE);
                saDuJoErG.setLineWidth(2);
                saDuJoErG.setLineDashes(3, 5);
                saDuJoErG.strokeLine(saDuJoErSx, saDuJoErSy, saDuJoErEx, saDuJoErEy);
                saDuJoErG.setLineDashes((double[]) null);
                saDuJoErFlecha(saDuJoErG, saDuJoErSx, saDuJoErSy, saDuJoErEx, saDuJoErEy);
            }
            double saDuJoErR = Math.max(4, Math.min(7, celdaW / 7));
            saDuJoErG.setFill(Color.WHITE);
            saDuJoErG.fillOval(saDuJoErEx - saDuJoErR, saDuJoErEy - saDuJoErR, saDuJoErR * 2, saDuJoErR * 2);
            saDuJoErSalidaAnterior = new int[]{saDuJoErP.getColumna() + saDuJoErUltimo.columna(), saDuJoErP.getFila() + saDuJoErUltimo.fila()};
            // cuadradito donde sale el cable hacia la siguiente pieza
            saDuJoErG.setStroke(Color.WHITE);
            saDuJoErG.setLineWidth(1.5);
            saDuJoErG.strokeRect(saDuJoErCx(saDuJoErSalidaAnterior[0]) - saDuJoErR, saDuJoErCy(saDuJoErSalidaAnterior[1]) - saDuJoErR, saDuJoErR * 2, saDuJoErR * 2);
        }
        saDuJoErDibujarNuevo(saDuJoErG);
    }

    private void saDuJoErDibujarNuevo(GraphicsContext saDuJoErG) {
        if (dibujo == null) {
            return;
        }
        int saDuJoErC0 = Math.min(dibujo[0], dibujo[2]);
        int saDuJoErF0 = Math.min(dibujo[1], dibujo[3]);
        int saDuJoErW = Math.abs(dibujo[2] - dibujo[0]) + 1;
        int saDuJoErH = Math.abs(dibujo[3] - dibujo[1]) + 1;
        saDuJoErG.setFill(Color.web("#2f9bff", 0.18));
        saDuJoErG.fillRect(ox + saDuJoErC0 * celdaW, oy + saDuJoErF0 * celdaH, saDuJoErW * celdaW, saDuJoErH * celdaH);
        saDuJoErG.setStroke(Color.web("#2f9bff"));
        saDuJoErG.setLineWidth(2);
        saDuJoErG.setLineDashes(6, 4);
        saDuJoErG.strokeRect(ox + saDuJoErC0 * celdaW, oy + saDuJoErF0 * celdaH, saDuJoErW * celdaW, saDuJoErH * celdaH);
        saDuJoErG.setLineDashes((double[]) null);
        saDuJoErG.setFill(TEXTO);
        saDuJoErG.setFont(Font.font("System", FontWeight.BOLD, 12));
        saDuJoErG.setTextAlign(TextAlignment.CENTER);
        saDuJoErG.setTextBaseline(VPos.CENTER);
        saDuJoErG.fillText(saDuJoErW + " x " + saDuJoErH, ox + (saDuJoErC0 + saDuJoErW / 2.0) * celdaW, oy + (saDuJoErF0 + saDuJoErH / 2.0) * celdaH);
    }

    private double saDuJoErCx(int saDuJoErCol) {
        return ox + saDuJoErCol * celdaW + celdaW / 2;
    }

    private double saDuJoErCy(int saDuJoErFila) {
        return oy + saDuJoErFila * celdaH + celdaH / 2;
    }

    private void saDuJoErFlecha(GraphicsContext saDuJoErG, double saDuJoErAx, double saDuJoErAy, double saDuJoErBx, double saDuJoErBy) {
        double saDuJoErAng = Math.atan2(saDuJoErBy - saDuJoErAy, saDuJoErBx - saDuJoErAx);
        double saDuJoErMx = (saDuJoErAx + saDuJoErBx) / 2;
        double saDuJoErMy = (saDuJoErAy + saDuJoErBy) / 2;
        double saDuJoErT = 8;
        saDuJoErG.setFill(Color.WHITE);
        saDuJoErG.fillPolygon(
                new double[]{saDuJoErMx + saDuJoErT * Math.cos(saDuJoErAng), saDuJoErMx + saDuJoErT * Math.cos(saDuJoErAng + 2.5), saDuJoErMx + saDuJoErT * Math.cos(saDuJoErAng - 2.5)},
                new double[]{saDuJoErMy + saDuJoErT * Math.sin(saDuJoErAng), saDuJoErMy + saDuJoErT * Math.sin(saDuJoErAng + 2.5), saDuJoErMy + saDuJoErT * Math.sin(saDuJoErAng - 2.5)},
                3);
    }

    // ------------------------------------------------------------ utilidades de interfaz

    private static Button saDuJoErBoton(String saDuJoErTexto, Feather saDuJoErIcono, Runnable saDuJoErAccion, String saDuJoErAyuda) {
        Button saDuJoErB = new Button(saDuJoErTexto, new FontIcon(saDuJoErIcono));
        saDuJoErB.setMinWidth(Region.USE_PREF_SIZE);
        saDuJoErB.setOnAction(saDuJoErE -> saDuJoErAccion.run());
        if (saDuJoErAyuda != null) {
            saDuJoErB.setTooltip(new Tooltip(saDuJoErAyuda));
        }
        return saDuJoErB;
    }

    private static Button saDuJoErBotonIcono(Feather saDuJoErIcono, String saDuJoErAyuda, Runnable saDuJoErAccion) {
        Button saDuJoErB = new Button(null, new FontIcon(saDuJoErIcono));
        saDuJoErB.setTooltip(new Tooltip(saDuJoErAyuda));
        saDuJoErB.setOnAction(saDuJoErE -> saDuJoErAccion.run());
        return saDuJoErB;
    }

    private static Label saDuJoErEtiqueta(String saDuJoErT) {
        Label saDuJoErL = new Label(saDuJoErT);
        saDuJoErL.getStyleClass().add("etiqueta");
        saDuJoErL.setWrapText(true);
        return saDuJoErL;
    }

    private static Label saDuJoErMini(String saDuJoErT) {
        Label saDuJoErL = new Label(saDuJoErT);
        saDuJoErL.getStyleClass().add("mini");
        return saDuJoErL;
    }
}
