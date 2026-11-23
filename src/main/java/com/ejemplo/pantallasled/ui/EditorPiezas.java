package com.ejemplo.pantallasled.ui;

import com.ejemplo.pantallasled.model.*;
import com.ejemplo.pantallasled.service.RecorridoCableado;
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
public class EditorPiezas extends HBox {

    private static final Color FONDO = Color.web("#0a0d11");
    private static final Color REJILLA = Color.web("#ffffff", 0.06);
    private static final Color TEXTO = Color.web("#e6edf3");
    private static final Color SUAVE = Color.web("#8b98a5");

    private final ObservableList<Pieza> piezas = FXCollections.observableArrayList();
    private final Canvas canvas = new Canvas();
    private final ListView<Pieza> lista = new ListView<>(piezas);
    private final TextField txtNombre = new TextField();
    private final Spinner<Integer> spCol = new Spinner<>();
    private final Spinner<Integer> spFila = new Spinner<>();
    private final Spinner<Integer> spAncho = new Spinner<>();
    private final Spinner<Integer> spAlto = new Spinner<>();
    private final ComboBox<Esquina> cbEntrada = new ComboBox<>();
    private final ComboBox<SentidoCableado> cbSentido = new ComboBox<>();
    private final VBox formulario = new VBox(6);
    private final Label lblAyuda = new Label();

    private Runnable alCambiar = () -> { };
    private Supplier<Pieza> piezaBase = () -> Pieza.builder().nombre("Main").ancho(4).alto(3)
            .entrada(Esquina.ABAJO_IZQUIERDA).sentido(SentidoCableado.HORIZONTAL).build();
    private ResultadoPantalla resultado;
    private double proporcion = 1;
    private boolean llenando;

    // geometria del ultimo dibujo y estado del raton
    private double ox, oy, celdaW, celdaH;
    private int colsVista, filasVista;
    private int arrastrando = -1;
    private int agarreX, agarreY;
    private int[] dibujo; // col0, fila0, col1, fila1 mientras se dibuja una pieza nueva

    public EditorPiezas() {
        setSpacing(12);
        getStyleClass().add("editor-piezas");

        // ---------------- zona de dibujo
        Pane lienzo = new Pane(canvas) {
            @Override
            protected void layoutChildren() {
                if (canvas.getWidth() != getWidth() || canvas.getHeight() != getHeight()) {
                    canvas.setWidth(getWidth());
                    canvas.setHeight(getHeight());
                    dibujar();
                }
            }
        };
        lienzo.setMinSize(300, 220);
        lienzo.getStyleClass().add("mapa-cableado");
        VBox.setVgrow(lienzo, Priority.ALWAYS);
        canvas.setOnMousePressed(this::alPresionar);
        canvas.setOnMouseDragged(this::alArrastrar);
        canvas.setOnMouseReleased(this::alSoltar);
        canvas.setOnMouseMoved(e -> canvas.setCursor(indiceEn(e.getX(), e.getY()) >= 0 ? Cursor.MOVE : Cursor.CROSSHAIR));

        Label titulo = new Label("Forma de la pantalla");
        titulo.getStyleClass().add("titulo-seccion");
        lblAyuda.setWrapText(true);
        lblAyuda.getStyleClass().add("texto-suave");

        FlowPane plantillas = new FlowPane(8, 6,
                boton("Pantalla + 2 lingotes", Feather.COLUMNS, this::plantillaLingotes,
                        "Como el dibujo: PC → lingote derecho (sube) → pantalla general (zigzag) → lingote izquierdo (baja)"),
                boton("Agregar pantalla", Feather.SQUARE, () -> agregar("Pantalla", 4, 3, Esquina.ABAJO_IZQUIERDA, SentidoCableado.HORIZONTAL), null),
                boton("Agregar lingote", Feather.SIDEBAR, () -> agregar("Lingote", 1, 5, Esquina.ABAJO_IZQUIERDA, SentidoCableado.VERTICAL), null),
                boton("Escalera", Feather.BAR_CHART_2, this::plantillaEscalera, "Pirámide de escalones (como la forma irregular de NovaLCT)"),
                boton("Volver a rectangular", Feather.MAXIMIZE, this::quitarTodo, "Una sola pantalla rectangular, sin piezas"));
        VBox izquierda = new VBox(8, titulo, lblAyuda, plantillas, lienzo);
        izquierda.getStyleClass().add("tarjeta");
        HBox.setHgrow(izquierda, Priority.ALWAYS);

        // ---------------- lista (orden del cable) y formulario
        lista.setPrefHeight(170);
        lista.setCellFactory(l -> new ListCell<>() {
            @Override
            protected void updateItem(Pieza p, boolean vacio) {
                super.updateItem(p, vacio);
                if (vacio || p == null) {
                    setText(null);
                    setGraphic(null);
                    return;
                }
                int i = getIndex();
                Rectangle r = new Rectangle(10, 10, color(i));
                r.setArcWidth(3);
                r.setArcHeight(3);
                setGraphic(r);
                Esquina e = p.getEntrada();
                setText((i + 1) + ". " + p.getNombre() + "   " + p.getAncho() + "x" + p.getAlto() + "  ·  entra "
                        + (e == null ? "?" : (e.esAbajo() ? "abajo " : "arriba ") + (e.esIzquierda() ? "izq." : "der.")));
            }
        });
        lista.getSelectionModel().selectedIndexProperty().addListener((o, a, b) -> llenarFormulario());

        HBox botonesOrden = new HBox(6,
                botonIcono(Feather.ARROW_UP, "El cable pasa antes por esta pieza", () -> mover(-1)),
                botonIcono(Feather.ARROW_DOWN, "El cable pasa después por esta pieza", () -> mover(1)),
                botonIcono(Feather.COPY, "Duplicar la pieza", this::duplicar),
                botonIcono(Feather.TRASH_2, "Eliminar la pieza", this::eliminar));

        Spinners.entero(spCol, 0, 60, 0);
        Spinners.entero(spFila, 0, 40, 0);
        Spinners.entero(spAncho, 1, 60, 1);
        Spinners.entero(spAlto, 1, 40, 1);
        cbEntrada.getItems().setAll(Esquina.values());
        cbSentido.getItems().setAll(SentidoCableado.values());
        for (Control c : List.of(spCol, spFila, spAncho, spAlto, cbEntrada, cbSentido, txtNombre)) {
            c.setMaxWidth(Double.MAX_VALUE);
        }
        txtNombre.textProperty().addListener((o, a, b) -> aplicarFormulario());
        for (Spinner<Integer> s : List.of(spCol, spFila, spAncho, spAlto)) {
            s.getEditor().textProperty().addListener((o, a, b) -> aplicarFormulario());
            s.valueProperty().addListener((o, a, b) -> aplicarFormulario());
        }
        cbEntrada.valueProperty().addListener((o, a, b) -> aplicarFormulario());
        cbSentido.valueProperty().addListener((o, a, b) -> aplicarFormulario());

        GridPane pos = new GridPane();
        pos.setHgap(8);
        pos.setVgap(2);
        ColumnConstraints mitad = new ColumnConstraints();
        mitad.setPercentWidth(50);
        pos.getColumnConstraints().addAll(mitad, mitad);
        pos.add(mini("Columna (desde la izq.)"), 0, 0);
        pos.add(mini("Fila (desde arriba)"), 1, 0);
        pos.add(spCol, 0, 1);
        pos.add(spFila, 1, 1);
        pos.add(mini("Ancho (gabinetes)"), 0, 2);
        pos.add(mini("Alto (gabinetes)"), 1, 2);
        pos.add(spAncho, 0, 3);
        pos.add(spAlto, 1, 3);

        formulario.getChildren().addAll(etiqueta("Nombre (así se llamará el slice en Resolume)"), txtNombre, pos,
                etiqueta("Esquina por donde entra el cable (de frente)"), cbEntrada,
                etiqueta("Zigzag dentro de la pieza"), cbSentido);

        Label tituloLista = new Label("Orden del cable");
        tituloLista.getStyleClass().add("titulo-seccion");
        Label ayudaLista = new Label("De arriba hacia abajo: la primera pieza recibe el cable de la emisora.");
        ayudaLista.setWrapText(true);
        ayudaLista.getStyleClass().add("texto-suave");
        VBox derecha = new VBox(8, tituloLista, ayudaLista, lista, botonesOrden, new Separator(), formulario);
        derecha.getStyleClass().addAll("tarjeta", "columna-revision");
        derecha.setPrefWidth(320);
        derecha.setMinWidth(300);
        ScrollPane scroll = new ScrollPane(derecha);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("transparente");
        scroll.setMinWidth(320);

        getChildren().addAll(izquierda, scroll);
        setPadding(new Insets(0));
        llenarFormulario();
    }

    // ------------------------------------------------------------ API para el diseñador

    public void setAlCambiar(Runnable accion) {
        this.alCambiar = accion == null ? () -> { } : accion;
    }

    /** Pieza que representa la pantalla rectangular actual (para las plantillas). */
    public void setPiezaBase(Supplier<Pieza> base) {
        this.piezaBase = base;
    }

    /** Carga las piezas de un proyecto sin avisar cambios. */
    public void setPiezas(List<Pieza> nuevas) {
        llenando = true;
        piezas.setAll(nuevas == null ? List.of() : nuevas);
        lista.getSelectionModel().clearSelection();
        if (!piezas.isEmpty()) {
            lista.getSelectionModel().select(0);
        }
        llenando = false;
        llenarFormulario();
        dibujar();
    }

    public List<Pieza> getPiezas() {
        return piezas;
    }

    /** Resultado calculado: se usa para pintar cada gabinete con el color de su puerto. */
    public void mostrar(ResultadoPantalla r) {
        this.resultado = r;
        if (r != null && r.gabineteMmX() > 0) {
            proporcion = (double) r.gabineteMmY() / r.gabineteMmX();
        }
        actualizarAyuda();
        dibujar();
    }

    // ------------------------------------------------------------ acciones

    private void cambio() {
        lista.refresh();
        actualizarAyuda();
        dibujar();
        if (!llenando) {
            alCambiar.run();
        }
    }

    private void agregar(String nombre, int ancho, int alto, Esquina entrada, SentidoCableado sentido) {
        int col = piezas.stream().mapToInt(p -> p.getColumna() + p.getAncho()).max().orElse(-1) + 1;
        agregar(Pieza.builder().nombre(nombreLibre(nombre)).columna(col).fila(0).ancho(ancho).alto(alto)
                .entrada(entrada).sentido(sentido).build());
    }

    private void agregar(Pieza p) {
        piezas.add(p);
        lista.getSelectionModel().select(piezas.size() - 1);
        cambio();
    }

    private void plantillaLingotes() {
        if (!piezas.isEmpty() && !confirmar("Se reemplazan las piezas actuales por la plantilla.")) {
            return;
        }
        Pieza base = piezaBase.get();
        int w = Math.max(1, base.getAncho());
        int h = Math.max(1, base.getAlto());
        llenando = true;
        piezas.setAll(
                Pieza.builder().nombre("RI").columna(w + 3).fila(0).ancho(1).alto(h + 1)
                        .entrada(Esquina.ABAJO_IZQUIERDA).sentido(SentidoCableado.VERTICAL).build(),
                Pieza.builder().nombre("Main").columna(2).fila(0).ancho(w).alto(h)
                        .entrada(Esquina.ABAJO_DERECHA).sentido(SentidoCableado.HORIZONTAL).build(),
                Pieza.builder().nombre("LO").columna(0).fila(0).ancho(1).alto(h + 1)
                        .entrada(Esquina.ARRIBA_IZQUIERDA).sentido(SentidoCableado.VERTICAL).build());
        lista.getSelectionModel().select(1);
        llenando = false;
        cambio();
    }

    private void plantillaEscalera() {
        if (!piezas.isEmpty() && !confirmar("Se reemplazan las piezas actuales por la plantilla.")) {
            return;
        }
        // tres escalones centrados: el cable sube por la izquierda de cada escalon
        llenando = true;
        piezas.setAll(
                Pieza.builder().nombre("Base").columna(0).fila(4).ancho(10).alto(2)
                        .entrada(Esquina.ABAJO_IZQUIERDA).sentido(SentidoCableado.VERTICAL).build(),
                Pieza.builder().nombre("Medio").columna(2).fila(2).ancho(6).alto(2)
                        .entrada(Esquina.ABAJO_DERECHA).sentido(SentidoCableado.VERTICAL).build(),
                Pieza.builder().nombre("Punta").columna(4).fila(0).ancho(2).alto(2)
                        .entrada(Esquina.ABAJO_IZQUIERDA).sentido(SentidoCableado.VERTICAL).build());
        lista.getSelectionModel().select(0);
        llenando = false;
        cambio();
    }

    private void quitarTodo() {
        if (piezas.isEmpty() || !confirmar("La pantalla vuelve a ser un solo rectángulo (medida y cableado del formulario).")) {
            return;
        }
        piezas.clear();
        cambio();
    }

    private void mover(int delta) {
        int i = lista.getSelectionModel().getSelectedIndex();
        int j = i + delta;
        if (i < 0 || j < 0 || j >= piezas.size()) {
            return;
        }
        Pieza p = piezas.remove(i);
        piezas.add(j, p);
        lista.getSelectionModel().select(j);
        cambio();
    }

    private void duplicar() {
        Pieza p = seleccionada();
        if (p != null) {
            agregar(p.toBuilder().nombre(nombreLibre(p.getNombre()))
                    .columna(p.getColumna() + p.getAncho() + 1).build());
        }
    }

    private void eliminar() {
        int i = lista.getSelectionModel().getSelectedIndex();
        if (i >= 0) {
            piezas.remove(i);
            if (!piezas.isEmpty()) {
                lista.getSelectionModel().select(Math.min(i, piezas.size() - 1));
            }
            cambio();
        }
    }

    private Pieza seleccionada() {
        int i = lista.getSelectionModel().getSelectedIndex();
        return i >= 0 && i < piezas.size() ? piezas.get(i) : null;
    }

    private void llenarFormulario() {
        Pieza p = seleccionada();
        formulario.setDisable(p == null);
        if (p == null) {
            return;
        }
        boolean antes = llenando;
        llenando = true;
        txtNombre.setText(p.getNombre());
        spCol.getValueFactory().setValue(p.getColumna());
        spFila.getValueFactory().setValue(p.getFila());
        spAncho.getValueFactory().setValue(p.getAncho());
        spAlto.getValueFactory().setValue(p.getAlto());
        cbEntrada.setValue(p.getEntrada());
        cbSentido.setValue(p.getSentido());
        llenando = antes;
        dibujar();
    }

    private void aplicarFormulario() {
        Pieza p = seleccionada();
        if (llenando || p == null) {
            return;
        }
        String nombre = txtNombre.getText() == null ? "" : txtNombre.getText().trim();
        p.setNombre(nombre.isEmpty() ? "Pieza" : (nombre.length() > 30 ? nombre.substring(0, 30) : nombre));
        p.setColumna(Spinners.leerEntero(spCol));
        p.setFila(Spinners.leerEntero(spFila));
        p.setAncho(Spinners.leerEntero(spAncho));
        p.setAlto(Spinners.leerEntero(spAlto));
        if (cbEntrada.getValue() != null) {
            p.setEntrada(cbEntrada.getValue());
        }
        if (cbSentido.getValue() != null) {
            p.setSentido(cbSentido.getValue());
        }
        cambio();
    }

    private String nombreLibre(String base) {
        String limpio = base.replaceAll("\\s+\\d+$", "");
        if (piezas.stream().noneMatch(p -> p.getNombre().equalsIgnoreCase(limpio))) {
            return limpio;
        }
        for (int n = 2; ; n++) {
            String nombre = limpio + " " + n;
            if (piezas.stream().noneMatch(p -> p.getNombre().equalsIgnoreCase(nombre))) {
                return nombre;
            }
        }
    }

    private void actualizarAyuda() {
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

    private boolean confirmar(String texto) {
        Alert a = new Alert(Alert.AlertType.CONFIRMATION, texto, ButtonType.OK, ButtonType.CANCEL);
        a.setHeaderText(null);
        a.setTitle("Piezas");
        if (getScene() != null) {
            a.initOwner(getScene().getWindow());
        }
        return a.showAndWait().filter(b -> b == ButtonType.OK).isPresent();
    }

    // ------------------------------------------------------------ raton

    private int[] celdaEn(double x, double y) {
        if (celdaW <= 0) {
            return null;
        }
        int c = (int) Math.floor((x - ox) / celdaW);
        int f = (int) Math.floor((y - oy) / celdaH);
        return new int[]{Math.max(0, Math.min(colsVista - 1, c)), Math.max(0, Math.min(filasVista - 1, f))};
    }

    private int indiceEn(double x, double y) {
        if (celdaW <= 0) {
            return -1;
        }
        int c = (int) Math.floor((x - ox) / celdaW);
        int f = (int) Math.floor((y - oy) / celdaH);
        // la ultima pieza de la lista esta "encima"
        for (int i = piezas.size() - 1; i >= 0; i--) {
            if (piezas.get(i).contiene(c, f)) {
                return i;
            }
        }
        return -1;
    }

    private void alPresionar(MouseEvent e) {
        int[] celda = celdaEn(e.getX(), e.getY());
        if (celda == null) {
            return;
        }
        int i = indiceEn(e.getX(), e.getY());
        if (i >= 0) {
            lista.getSelectionModel().select(i);
            Pieza p = piezas.get(i);
            if (e.getButton() == MouseButton.SECONDARY) {
                Esquina[] todas = Esquina.values();
                p.setEntrada(todas[(p.getEntrada().ordinal() + 1) % todas.length]);
                llenarFormulario();
                cambio();
                return;
            }
            arrastrando = i;
            agarreX = celda[0] - p.getColumna();
            agarreY = celda[1] - p.getFila();
        } else if (e.getButton() == MouseButton.PRIMARY) {
            dibujo = new int[]{celda[0], celda[1], celda[0], celda[1]};
            dibujar();
        }
    }

    private void alArrastrar(MouseEvent e) {
        int[] celda = celdaEn(e.getX(), e.getY());
        if (celda == null) {
            return;
        }
        if (arrastrando >= 0 && arrastrando < piezas.size()) {
            Pieza p = piezas.get(arrastrando);
            int col = Math.max(0, celda[0] - agarreX);
            int fila = Math.max(0, celda[1] - agarreY);
            if (col != p.getColumna() || fila != p.getFila()) {
                p.setColumna(col);
                p.setFila(fila);
                llenarFormulario();
                cambio();
            }
        } else if (dibujo != null) {
            dibujo[2] = celda[0];
            dibujo[3] = celda[1];
            dibujar();
        }
    }

    private void alSoltar(MouseEvent e) {
        arrastrando = -1;
        if (dibujo != null) {
            int[] fin = celdaEn(e.getX(), e.getY());
            if (fin != null) {
                dibujo[2] = fin[0];
                dibujo[3] = fin[1];
            }
            int c0 = Math.min(dibujo[0], dibujo[2]);
            int f0 = Math.min(dibujo[1], dibujo[3]);
            int w = Math.abs(dibujo[2] - dibujo[0]) + 1;
            int h = Math.abs(dibujo[3] - dibujo[1]) + 1;
            dibujo = null;
            if (w * h > 1) {
                boolean lingote = w == 1 || h == 1;
                agregar(Pieza.builder().nombre(nombreLibre(lingote ? "Lingote" : "Pantalla"))
                        .columna(c0).fila(f0).ancho(w).alto(h)
                        .entrada(Esquina.ABAJO_IZQUIERDA)
                        .sentido(h > w ? SentidoCableado.VERTICAL : SentidoCableado.HORIZONTAL).build());
            } else {
                lista.getSelectionModel().clearSelection();
                dibujar();
            }
        }
    }

    // ------------------------------------------------------------ dibujo

    private static Color color(int indice) {
        return ColoresPuerto.color(indice + 1);
    }

    private void dibujar() {
        GraphicsContext g = canvas.getGraphicsContext2D();
        double w = canvas.getWidth();
        double h = canvas.getHeight();
        g.setFill(FONDO);
        g.fillRect(0, 0, w, h);
        if (w < 20 || h < 20) {
            return;
        }
        int maxCol = piezas.stream().mapToInt(p -> p.getColumna() + p.getAncho()).max().orElse(0);
        int maxFila = piezas.stream().mapToInt(p -> p.getFila() + p.getAlto()).max().orElse(0);
        colsVista = Math.max(14, maxCol + 3);
        filasVista = Math.max(7, maxFila + 2);

        double margen = 26;
        double margenAbajo = 40;
        celdaW = Math.min((w - margen * 2) / colsVista, (h - margen - margenAbajo) / filasVista / proporcion);
        celdaH = celdaW * proporcion;
        ox = (w - celdaW * colsVista) / 2;
        oy = margen;

        // cuadricula
        g.setStroke(REJILLA);
        g.setLineWidth(1);
        for (int c = 0; c <= colsVista; c++) {
            g.strokeLine(ox + c * celdaW, oy, ox + c * celdaW, oy + filasVista * celdaH);
        }
        for (int f = 0; f <= filasVista; f++) {
            g.strokeLine(ox, oy + f * celdaH, ox + colsVista * celdaW, oy + f * celdaH);
        }
        g.setFill(SUAVE);
        g.setFont(Font.font("System", 9));
        g.setTextAlign(TextAlignment.CENTER);
        g.setTextBaseline(VPos.BOTTOM);
        int paso = Math.max(1, (int) Math.ceil(16 / celdaW));
        for (int c = 0; c < colsVista; c += paso) {
            g.fillText(String.valueOf(c + 1), ox + c * celdaW + celdaW / 2, oy - 3);
        }
        g.setTextAlign(TextAlignment.LEFT);
        g.setTextBaseline(VPos.TOP);
        g.setFont(Font.font("System", FontWeight.BOLD, 10));
        g.fillText("VISTA DE FRENTE", 6, 4);

        if (piezas.isEmpty()) {
            g.setFill(SUAVE);
            g.setFont(Font.font("System", 13));
            g.setTextAlign(TextAlignment.CENTER);
            g.setTextBaseline(VPos.CENTER);
            g.fillText("Pantalla rectangular. Arrastra aquí para dibujar la primera pieza\n"
                    + "o elige una plantilla (por ejemplo, Pantalla + 2 lingotes).", w / 2, oy + filasVista * celdaH / 2);
            dibujarNuevo(g);
            return;
        }

        // gabinetes con el color del puerto que los lleva (sale del calculo real)
        double hueco = Math.min(2, celdaW * 0.05);
        if (resultado != null) {
            for (Gabinete gab : resultado.recorrido()) {
                if (gab.columna() >= colsVista || gab.fila() >= filasVista) {
                    continue;
                }
                Color c = ColoresPuerto.color(gab.puerto());
                double x = ox + gab.columna() * celdaW + hueco;
                double y = oy + gab.fila() * celdaH + hueco;
                g.setFill(c.deriveColor(0, 1, 1, 0.22));
                g.fillRect(x, y, celdaW - hueco * 2, celdaH - hueco * 2);
                g.setStroke(c.deriveColor(0, 1, 1, 0.55));
                g.setLineWidth(1);
                g.strokeRect(x, y, celdaW - hueco * 2, celdaH - hueco * 2);
            }
            // camino del cable dentro de cada puerto
            g.setLineCap(StrokeLineCap.ROUND);
            Gabinete ant = null;
            for (Gabinete gab : resultado.recorrido()) {
                if (ant != null && ant.puerto() == gab.puerto()) {
                    g.setStroke(ColoresPuerto.color(gab.puerto()));
                    g.setLineWidth(Math.max(1.2, Math.min(2.5, celdaW / 18)));
                    g.strokeLine(cx(ant.columna()), cy(ant.fila()), cx(gab.columna()), cy(gab.fila()));
                }
                ant = gab;
            }
        }

        // contorno, nombre y orden de cada pieza
        int sel = lista.getSelectionModel().getSelectedIndex();
        for (int i = 0; i < piezas.size(); i++) {
            Pieza p = piezas.get(i);
            double x = ox + p.getColumna() * celdaW;
            double y = oy + p.getFila() * celdaH;
            double pw = p.getAncho() * celdaW;
            double ph = p.getAlto() * celdaH;
            g.setStroke(i == sel ? Color.WHITE : color(i).deriveColor(0, 0.4, 1.4, 0.9));
            g.setLineWidth(i == sel ? 2.5 : 1.5);
            if (i != sel) {
                g.setLineDashes(6, 4);
            }
            g.strokeRect(x, y, pw, ph);
            g.setLineDashes((double[]) null);

            String texto = (i + 1) + ". " + p.getNombre();
            g.setFont(Font.font("System", FontWeight.BOLD, Math.max(10, Math.min(13, celdaW / 3))));
            g.setTextAlign(TextAlignment.LEFT);
            g.setTextBaseline(VPos.TOP);
            double tw = texto.length() * 7.2 + 8;
            g.setFill(Color.web("#0a0d11", 0.85));
            g.fillRoundRect(x + 3, y + 3, tw, 17, 6, 6);
            g.setFill(TEXTO);
            g.fillText(texto, x + 7, y + 4);
        }

        // de una pieza a la siguiente: linea punteada blanca (cable entre piezas)
        int[] salidaAnterior = null;
        for (int i = 0; i < piezas.size(); i++) {
            Pieza p = piezas.get(i);
            if (p.getAncho() < 1 || p.getAlto() < 1 || p.getEntrada() == null || p.getSentido() == null) {
                continue;
            }
            List<Gabinete> local = RecorridoCableado.calcular(p.getAncho(), p.getAlto(), 1, 1,
                    p.getSentido(), p.getEntrada(), Integer.MAX_VALUE);
            Gabinete primero = local.get(0);
            Gabinete ultimo = local.get(local.size() - 1);
            int[] entrada = {p.getColumna() + primero.columna(), p.getFila() + primero.fila()};
            double ex = cx(entrada[0]);
            double ey = cy(entrada[1]);
            if (salidaAnterior == null) {
                // cable desde la emisora (PC / procesador)
                boolean abajo = p.getEntrada().esAbajo();
                double borde = abajo ? oy + filasVista * celdaH + 14 : oy - 14;
                g.setStroke(Color.WHITE);
                g.setLineWidth(2);
                g.setLineDashes(5, 4);
                g.strokeLine(ex, ey, ex, borde);
                g.setLineDashes((double[]) null);
                g.setFill(Color.WHITE);
                g.setFont(Font.font("System", FontWeight.BOLD, 11));
                g.setTextAlign(TextAlignment.CENTER);
                g.setTextBaseline(abajo ? VPos.TOP : VPos.BOTTOM);
                g.fillText("Emisora", ex, abajo ? borde + 1 : borde - 1);
            } else {
                double sx = cx(salidaAnterior[0]);
                double sy = cy(salidaAnterior[1]);
                g.setStroke(Color.WHITE);
                g.setLineWidth(2);
                g.setLineDashes(3, 5);
                g.strokeLine(sx, sy, ex, ey);
                g.setLineDashes((double[]) null);
                flecha(g, sx, sy, ex, ey);
            }
            double r = Math.max(4, Math.min(7, celdaW / 7));
            g.setFill(Color.WHITE);
            g.fillOval(ex - r, ey - r, r * 2, r * 2);
            salidaAnterior = new int[]{p.getColumna() + ultimo.columna(), p.getFila() + ultimo.fila()};
            // cuadradito donde sale el cable hacia la siguiente pieza
            g.setStroke(Color.WHITE);
            g.setLineWidth(1.5);
            g.strokeRect(cx(salidaAnterior[0]) - r, cy(salidaAnterior[1]) - r, r * 2, r * 2);
        }
        dibujarNuevo(g);
    }

    private void dibujarNuevo(GraphicsContext g) {
        if (dibujo == null) {
            return;
        }
        int c0 = Math.min(dibujo[0], dibujo[2]);
        int f0 = Math.min(dibujo[1], dibujo[3]);
        int w = Math.abs(dibujo[2] - dibujo[0]) + 1;
        int h = Math.abs(dibujo[3] - dibujo[1]) + 1;
        g.setFill(Color.web("#2f9bff", 0.18));
        g.fillRect(ox + c0 * celdaW, oy + f0 * celdaH, w * celdaW, h * celdaH);
        g.setStroke(Color.web("#2f9bff"));
        g.setLineWidth(2);
        g.setLineDashes(6, 4);
        g.strokeRect(ox + c0 * celdaW, oy + f0 * celdaH, w * celdaW, h * celdaH);
        g.setLineDashes((double[]) null);
        g.setFill(TEXTO);
        g.setFont(Font.font("System", FontWeight.BOLD, 12));
        g.setTextAlign(TextAlignment.CENTER);
        g.setTextBaseline(VPos.CENTER);
        g.fillText(w + " x " + h, ox + (c0 + w / 2.0) * celdaW, oy + (f0 + h / 2.0) * celdaH);
    }

    private double cx(int col) {
        return ox + col * celdaW + celdaW / 2;
    }

    private double cy(int fila) {
        return oy + fila * celdaH + celdaH / 2;
    }

    private void flecha(GraphicsContext g, double ax, double ay, double bx, double by) {
        double ang = Math.atan2(by - ay, bx - ax);
        double mx = (ax + bx) / 2;
        double my = (ay + by) / 2;
        double t = 8;
        g.setFill(Color.WHITE);
        g.fillPolygon(
                new double[]{mx + t * Math.cos(ang), mx + t * Math.cos(ang + 2.5), mx + t * Math.cos(ang - 2.5)},
                new double[]{my + t * Math.sin(ang), my + t * Math.sin(ang + 2.5), my + t * Math.sin(ang - 2.5)},
                3);
    }

    // ------------------------------------------------------------ utilidades de interfaz

    private static Button boton(String texto, Feather icono, Runnable accion, String ayuda) {
        Button b = new Button(texto, new FontIcon(icono));
        b.setMinWidth(Region.USE_PREF_SIZE);
        b.setOnAction(e -> accion.run());
        if (ayuda != null) {
            b.setTooltip(new Tooltip(ayuda));
        }
        return b;
    }

    private static Button botonIcono(Feather icono, String ayuda, Runnable accion) {
        Button b = new Button(null, new FontIcon(icono));
        b.setTooltip(new Tooltip(ayuda));
        b.setOnAction(e -> accion.run());
        return b;
    }

    private static Label etiqueta(String t) {
        Label l = new Label(t);
        l.getStyleClass().add("etiqueta");
        l.setWrapText(true);
        return l;
    }

    private static Label mini(String t) {
        Label l = new Label(t);
        l.getStyleClass().add("mini");
        return l;
    }
}
