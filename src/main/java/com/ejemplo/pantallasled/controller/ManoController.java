package com.ejemplo.pantallasled.controller;

import com.ejemplo.pantallasled.mano.LienzoMano;
import com.ejemplo.pantallasled.mano.MapaMano;
import com.ejemplo.pantallasled.mano.MapaMano.Celda;
import com.ejemplo.pantallasled.mano.MapaMano.Modo;
import com.ejemplo.pantallasled.mano.MapaMano.Patron;
import com.ejemplo.pantallasled.mano.SeteoMano;
import com.ejemplo.pantallasled.model.Esquina;
import com.ejemplo.pantallasled.model.ResultadoPantalla;
import com.ejemplo.pantallasled.model.SentidoCableado;
import com.ejemplo.pantallasled.service.TarjetaNovastarService;
import com.ejemplo.pantallasled.tarjeta.InfoTarjeta;
import com.ejemplo.pantallasled.tarjeta.PlanSeteo;
import com.ejemplo.pantallasled.tarjeta.RespaldoTarjeta;
import com.ejemplo.pantallasled.tarjeta.ResultadoSeteo;
import com.ejemplo.pantallasled.ui.AbridorArchivos;
import com.ejemplo.pantallasled.ui.EstadoSesion;
import com.ejemplo.pantallasled.ui.Notificador;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.geometry.Bounds;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;
import javafx.stage.FileChooser;
import javafx.util.Duration;
import lombok.RequiredArgsConstructor;
import org.kordamp.ikonli.feather.Feather;
import org.kordamp.ikonli.javafx.FontIcon;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * «Setear a mano» en una sola pantalla, igual que el prototipo aprobado (v21). El dibujo es {@link MapaMano};
 * para escribir usa el mismo {@link TarjetaNovastarService} de siempre (respaldo, relectura y vuelta atrás).
 * Pasos: 1 Setear (solo RAM) › 2 Leer y comprobar (solo lectura) › Lo vi ordenado en el LED › 3 Guardar (una vez).
 */
@Component
@RequiredArgsConstructor
public class ManoController {

    private static final Logger LOG = LoggerFactory.getLogger(ManoController.class);

    private static final Map<Esquina, String> NOMBRE_ESQ = Map.of(
            Esquina.ARRIBA_IZQUIERDA, "arriba izquierda", Esquina.ARRIBA_DERECHA, "arriba derecha",
            Esquina.ABAJO_IZQUIERDA, "abajo izquierda", Esquina.ABAJO_DERECHA, "abajo derecha");

    /** En qué paso está el mapa respecto de la tarjeta. */
    enum Fase { EDITAR, RAM, LEIDO, GUARDADO, SIN_RESPUESTA, FALLO_GUARDAR }

    private enum Arrastre { NUMERAR, MARCAR_VACIO, QUITAR_VACIO }

    private final TarjetaNovastarService tarjetas;
    private final EstadoSesion estado;
    private final Notificador notificador;
    private final AbridorArchivos abridor;

    @Value("${logging.file.name:registros/led-setup.log}")
    private String archivoRegistro;

    @FXML private VBox raiz;
    @FXML private ToggleButton btnAutomatico;
    @FXML private ToggleButton btnMouse;
    @FXML private Button btnDeshacer;
    @FXML private Button btnReiniciar;
    @FXML private Button btnAbrir;
    @FXML private Button btnGuardarArchivo;
    @FXML private Button btnTraer;
    @FXML private Button btnRestaurar;
    @FXML private Button btnAtajos;
    @FXML private TextField txtCols;
    @FXML private TextField txtFilas;
    @FXML private TextField txtPw;
    @FXML private TextField txtPh;
    @FXML private Label lblPuertoTitulo;
    @FXML private ToggleButton btnPuerto1;
    @FXML private ToggleButton btnPuerto2;
    @FXML private CheckBox chkXY;
    @FXML private HBox boxPatrones;
    @FXML private Button btnAutocompletar;
    @FXML private Label lblPistaAuto;
    @FXML private Label lblEmisora;
    @FXML private Label lblTamano;
    @FXML private LienzoMano lienzo;
    @FXML private VBox panelDetalles;
    @FXML private Label lblDetallesTitulo;
    @FXML private VBox boxComprobacion;
    @FXML private Label lblNotaDetalles;
    @FXML private TextArea txtRegistro;
    @FXML private HBox lineaEstado;
    @FXML private Label lblMensaje;
    @FXML private HBox boxChips;
    @FXML private Button btnSetear;
    @FXML private Button btnComprobar;
    @FXML private CheckBox chkVisto;
    @FXML private Button btnGuardar;
    @FXML private ProgressIndicator progreso;
    @FXML private CheckBox chkNoProbado;
    @FXML private Button btnResultado;

    private final MapaMano mapa = new MapaMano();
    private final List<Button> botonesPatron = new ArrayList<>();
    private final Label[] cuentaPuerto = new Label[2];
    private final Region[] barraPuerto = new Region[2];

    private Fase fase = Fase.EDITAR;
    private PlanSeteo plan;
    /** Lo que se escribió en RAM (el plan, o el respaldo restaurado) y su respaldo. */
    private PlanSeteo planAplicado;
    private Path respaldoAplicado;
    private List<SeteoMano.Comprobacion> lectura;
    private boolean ocupado;
    private boolean leyendo;
    /** Guardar se intenta una sola vez por cada seteo: si no hay respuesta, no se repite. */
    private boolean guardarIntentado;
    /** true en cuanto el usuario cambió algo del mapa (ya no se llena solo con lo que leyó Buscar). */
    private boolean tocado;
    private Arrastre arrastre;
    private boolean actualizando;
    private String tituloResultado = "";
    private String notaResultado = "";
    /** Se crea en initialize(): crear controles en el constructor rompe el contexto de Spring sin JavaFX (pruebas). */
    private Tooltip ayuda;

    // ================================================================== armado

    @FXML
    public void initialize() {
        ToggleGroup modo = new ToggleGroup();
        btnAutomatico.setToggleGroup(modo);
        btnMouse.setToggleGroup(modo);
        ToggleGroup puertos = new ToggleGroup();
        btnPuerto1.setToggleGroup(puertos);
        btnPuerto2.setToggleGroup(puertos);
        btnPuerto1.setGraphic(graficoPuerto(0));
        btnPuerto2.setGraphic(graficoPuerto(1));

        for (Patron p : MapaMano.PATRONES) {
            Button b = new Button();
            b.getStyleClass().addAll("flat", "boton-patron");
            b.setGraphic(new Canvas(24, 24));
            String texto = "Entra " + NOMBRE_ESQ.get(p.esquina()) + ", "
                    + (p.sentido() == SentidoCableado.VERTICAL ? "por columnas" : "por filas");
            b.setTooltip(new Tooltip(texto));
            b.setAccessibleText(texto);
            b.setOnAction(e -> patron(p, texto));
            botonesPatron.add(b);
        }
        boxPatrones.getChildren().setAll(botonesPatron);

        for (TextField t : List.of(txtCols, txtFilas, txtPw, txtPh)) {
            // sin flechitas: solo dígitos; se aplica al pulsar Enter o al salir del campo
            t.setTextFormatter(new TextFormatter<String>(c -> c.getControlNewText().matches("\\d{0,4}") ? c : null));
            t.setOnAction(e -> aplicarTamano());
            t.focusedProperty().addListener((o, a, f) -> {
                if (!f) {
                    aplicarTamano();
                }
            });
        }
        chkXY.selectedProperty().addListener((o, a, b) -> lienzo.setDetalles(b));
        chkVisto.selectedProperty().addListener((o, a, b) -> pie());
        chkNoProbado.selectedProperty().addListener((o, a, b) -> pie());

        lienzo.setMapa(mapa);
        lienzo.setFocusTraversable(true);
        lienzo.addEventHandler(MouseEvent.MOUSE_PRESSED, this::presionar);
        lienzo.addEventHandler(MouseEvent.MOUSE_DRAGGED, this::arrastrar);
        lienzo.addEventHandler(MouseEvent.MOUSE_RELEASED, this::soltar);

        ayuda = new Tooltip();
        ayuda.setWrapText(true);
        ayuda.setMaxWidth(360);
        ayuda.setShowDuration(Duration.seconds(20));
        ayuda.setAutoHide(true);

        raiz.sceneProperty().addListener((o, antes, ahora) -> {
            if (antes != null) {
                antes.removeEventFilter(KeyEvent.KEY_PRESSED, this::tecla);
            }
            if (ahora != null) {
                ahora.addEventFilter(KeyEvent.KEY_PRESSED, this::tecla);
            }
        });

        estado.tarjetaProperty().addListener((o, a, t) -> tarjetaCambio(t));
        tarjetaCambio(estado.tarjetaProperty().get());
    }

    private HBox graficoPuerto(int i) {
        Region fondo = new Region();
        fondo.getStyleClass().add("barra-puerto");
        Region lleno = new Region();
        lleno.getStyleClass().add("barra-puerto-lleno");
        lleno.setMaxWidth(0);
        StackPane barra = new StackPane(fondo, lleno);
        StackPane.setAlignment(lleno, Pos.CENTER_LEFT);
        barra.setMinSize(40, 6);
        barra.setPrefSize(40, 6);
        barra.setMaxSize(40, 6);
        barraPuerto[i] = lleno;
        cuentaPuerto[i] = new Label("0");
        cuentaPuerto[i].getStyleClass().add("mono");
        HBox h = new HBox(6, new Label("Puerto " + (i + 1)), barra, cuentaPuerto[i]);
        h.setAlignment(Pos.CENTER_LEFT);
        return h;
    }

    private void tarjetaCambio(InfoTarjeta t) {
        // otra lectura en «Conectar»: lo que estaba en RAM ya no se puede asegurar desde aquí
        if (fase != Fase.EDITAR) {
            volverAEditar();
        }
        if (t != null && !tocado) {
            t.detalle().stream().flatMap(p -> p.receptoras().stream()).findFirst()
                    .ifPresent(r -> mapa.traer(t.totalReceptoras(), r.ancho(), r.alto()));
        }
        refrescar();
    }

    // ================================================================== mapa

    /** Después de cada cambio del dibujo: lo que estaba seteado ya no corresponde. */
    private void cambio() {
        tocado = true;
        if (fase != Fase.EDITAR) {
            volverAEditar();
        }
        refrescar();
    }

    private void volverAEditar() {
        fase = Fase.EDITAR;
        lectura = null;
        guardarIntentado = false;
        actualizando = true;
        chkVisto.setSelected(false);
        actualizando = false;
        btnResultado.setVisible(false);
        btnResultado.setManaged(false);
        panelDetalles.setVisible(false);
        panelDetalles.setManaged(false);
    }

    private void aplicarTamano() {
        if (actualizando) {
            return;
        }
        int c = leer(txtCols, mapa.columnas());
        int f = leer(txtFilas, mapa.filas());
        int w = leer(txtPw, mapa.pxAncho());
        int h = leer(txtPh, mapa.pxAlto());
        if (c != mapa.columnas() || f != mapa.filas() || w != mapa.pxAncho() || h != mapa.pxAlto()) {
            mapa.tamano(c, f, w, h);
            LOG.info("[Interfaz] Setear a mano: tamaño {}×{} gabinetes de {}×{} px", mapa.columnas(), mapa.filas(),
                    mapa.pxAncho(), mapa.pxAlto());
            cambio();
        } else {
            refrescar();     // vuelve a poner el número válido si se borró o se pasó del rango
        }
    }

    private static int leer(TextField t, int antes) {
        try {
            return Integer.parseInt(t.getText().trim());
        } catch (NumberFormatException e) {
            return antes;
        }
    }

    @FXML
    void modoAutomatico() {
        mapa.modo(Modo.AUTOMATICO);
        cambio();
    }

    @FXML
    void modoMouse() {
        mapa.modo(Modo.MOUSE);
        cambio();
    }

    @FXML
    void puerto1() {
        elegirPuerto(1);
    }

    @FXML
    void puerto2() {
        elegirPuerto(2);
    }

    private void elegirPuerto(int n) {
        if (mapa.puertoElegido() == n) {
            refrescar();
            return;
        }
        mapa.elegirPuerto(n);
        if (mapa.modo() == Modo.AUTOMATICO) {
            notificador.info("La pantalla empieza en el puerto " + n + "; si se llena, sigue en el " + (3 - n) + ".");
        } else {
            int hay = mapa.cadenaActiva().size();
            notificador.info(hay > 0 ? "Puerto " + n + ": sigues desde P:0" + n + " " + num(hay) + "."
                    : "Puerto " + n + ": clic donde entra su cable (P:0" + n + " #001).");
        }
        cambio();
    }

    private void patron(Patron p, String texto) {
        int pasan = mapa.patron(p);
        if (mapa.modo() == Modo.MOUSE) {
            notificador.info("Conexión rápida: " + texto.substring(0, 1).toLowerCase() + texto.substring(1) + "."
                    + (pasan > 0 ? " El puerto 1 se llenó: " + pasan + " siguen en el puerto 2." : ""));
        }
        cambio();
    }

    @FXML
    void autocompletar() {
        if (mapa.modo() != Modo.MOUSE) {
            return;
        }
        if (mapa.cadenaActiva().isEmpty()) {
            notificador.info("Primero haz clic donde entra el cable, o elige una Conexión rápida.");
            return;
        }
        int[] r = mapa.autocompletar();
        if (r == null) {
            notificador.info("Ya están todos numerados.");
            return;
        }
        LOG.info("[Interfaz] Setear a mano: Autocompletar agregó {}", r[0]);
        notificador.info("Autocompletado: se agregaron " + r[0] + "."
                + (r[1] > 0 ? " El puerto 1 se llenó: " + r[1] + " siguen en el puerto 2." : "")
                + " Revisa que siga el cable real.");
        cambio();
    }

    @FXML
    void deshacer() {
        if (mapa.deshacer()) {
            cambio();
        }
    }

    @FXML
    void reiniciar() {
        if (mapa.tieneAlgo()) {
            mapa.reiniciar();
            cambio();
        }
    }

    @FXML
    void traer() {
        InfoTarjeta t = estado.tarjetaProperty().get();
        var primera = t == null ? null : t.detalle().stream().flatMap(p -> p.receptoras().stream()).findFirst().orElse(null);
        if (primera == null) {
            notificador.info("Primero busca la tarjeta en «Conectar».");
            return;
        }
        mapa.traer(t.totalReceptoras(), primera.ancho(), primera.alto());
        LOG.info("[Interfaz] Setear a mano: traer de la tarjeta ({} receptoras de {}×{})", t.totalReceptoras(),
                primera.ancho(), primera.alto());
        notificador.info("De la tarjeta: " + t.totalReceptoras() + (t.totalReceptoras() == 1 ? " gabinete" : " gabinetes")
                + " de " + primera.ancho() + "×" + primera.alto() + " px. Acomoda la forma si no es así.");
        cambio();
    }

    // ------------------------------------------------------------------ mouse

    private void presionar(MouseEvent e) {
        lienzo.requestFocus();
        Celda k = lienzo.celdaEn(e.getX(), e.getY());
        if (k == null) {
            return;
        }
        if (e.getButton() == MouseButton.SECONDARY) {
            clicDerecho(k);
            return;
        }
        if (e.getButton() != MouseButton.PRIMARY) {
            return;
        }
        if (mapa.modo() == Modo.AUTOMATICO) {
            boolean marcar = !mapa.esVacia(k);
            if (mapa.vacioPresionar(k, marcar)) {
                arrastre = marcar ? Arrastre.MARCAR_VACIO : Arrastre.QUITAR_VACIO;
                cambio();
            }
            return;
        }
        if (mapa.esVacia(k)) {
            notificador.info("Ese lugar está vacío. Quítalo con clic derecho.");
            return;
        }
        if (mapa.numerar(k)) {
            arrastre = Arrastre.NUMERAR;
            cambio();
        }
    }

    private void arrastrar(MouseEvent e) {
        if (arrastre == null) {
            return;
        }
        Celda k = lienzo.celdaEn(e.getX(), e.getY());
        boolean cambio = switch (arrastre) {
            case NUMERAR -> mapa.numerarArrastrando(k);
            case MARCAR_VACIO -> mapa.vacioArrastrando(k, true);
            case QUITAR_VACIO -> mapa.vacioArrastrando(k, false);
        };
        if (cambio) {
            refrescar();
        }
    }

    private void soltar(MouseEvent e) {
        Arrastre a = arrastre;
        arrastre = null;
        if (a == null || a == Arrastre.NUMERAR) {
            return;
        }
        // en Automático un vacío corta el cable (es uno solo): se pasa a «Con el mouse» con el tramo que queda
        if (mapa.cortarSiHaceFalta()) {
            int hay = mapa.cadenaPuerto1().size() + mapa.cadenaPuerto2().size();
            notificador.info(hay > 0 ? "El cable se cortó en el vacío: llega hasta " + num(hay)
                    + ". Sigue con el mouse o pulsa Autocompletar." : "El cable entra por un vacío: haz clic donde entra el cable.");
            LOG.info("[Interfaz] Setear a mano: un vacío cortó el cable; pasa a «Con el mouse» con {} gabinetes", hay);
        }
        refrescar();
    }

    private void clicDerecho(Celda k) {
        if (mapa.modo() == Modo.AUTOMATICO) {
            if (mapa.esVacia(k) && mapa.vacioPresionar(k, false)) {
                cambio();
            }
            return;
        }
        int antes = mapa.cadenaActiva().indexOf(k);
        int quitados = mapa.clicDerecho(k);
        if (quitados > 1) {
            notificador.info(antes == 0 || mapa.cadenaActiva().isEmpty() ? "Se borró desde el inicio: todo el recorrido de ese puerto."
                    : "Se borraron " + num(mapa.cadenaActiva().size() + 1) + " y los " + (quitados - 1) + " que seguían en el cable.");
        }
        cambio();
    }

    // ------------------------------------------------------------------ teclado

    private void tecla(KeyEvent e) {
        if (!enPantalla() || e.getTarget() instanceof TextInputControl
                || (raiz.getScene() != null && raiz.getScene().getFocusOwner() instanceof TextInputControl)) {
            return;
        }
        KeyCode k = e.getCode();
        boolean raton = mapa.modo() == Modo.MOUSE;
        if (e.isShortcutDown()) {
            switch (k) {
                case Z -> { if (!btnDeshacer.isDisabled()) deshacer(); }
                case ENTER -> { if (!btnSetear.isDisabled()) setear(); }
                case S -> { if (!btnGuardarArchivo.isDisabled()) guardarArchivo(); }
                case O -> abrirArchivo();
                default -> { return; }
            }
            e.consume();
            return;
        }
        if (e.isAltDown()) {
            return;
        }
        switch (k) {
            case UP, DOWN, LEFT, RIGHT -> {
                if (!raton) return;
                int dc = k == KeyCode.LEFT ? -1 : k == KeyCode.RIGHT ? 1 : 0;
                int df = k == KeyCode.UP ? -1 : k == KeyCode.DOWN ? 1 : 0;
                String error = mapa.flecha(dc, df);
                if (error != null) notificador.info(error); else cambio();
            }
            case A -> { if (raton) autocompletar(); else return; }
            case DIGIT1, NUMPAD1 -> elegirPuerto(1);
            case DIGIT2, NUMPAD2 -> elegirPuerto(2);
            case BACK_SPACE -> { if (raton && mapa.quitarUltimo()) cambio(); else return; }
            default -> { return; }
        }
        e.consume();
    }

    private boolean enPantalla() {
        for (Node n = raiz; n != null; n = n.getParent()) {
            if (!n.isVisible()) {
                return false;
            }
        }
        return raiz.getScene() != null;
    }

    @FXML
    void atajos() {
        ayuda.setText(mapa.modo() == Modo.MOUSE
                ? "Clic o arrastrar: numerar\n← ↑ → ↓: sigue desde el último\nA: autocompletar · 1 / 2: puerto\n"
                + "Clic derecho en un numerado: corta el cable ahí\nClic derecho en uno sin número: lo deja vacío (otra vez lo quita)\n"
                + "Retroceso: quita el último\nCtrl+Z: deshacer · Ctrl+Enter: setear\nCtrl+S / Ctrl+O: guardar / abrir archivo"
                : "Clic o arrastrar: marcar o quitar vacíos\n1 / 2: puerto donde empieza\n"
                + "Ctrl+Z: deshacer · Ctrl+Enter: setear\nCtrl+S / Ctrl+O: guardar / abrir archivo");
        Bounds b = btnAtajos.localToScreen(btnAtajos.getBoundsInLocal());
        if (b != null) {
            ayuda.show(btnAtajos, b.getMinX() - 300, b.getMaxY() + 4);
        }
    }

    // ------------------------------------------------------------------ archivo (no toca la tarjeta)

    private FileChooser elegirArchivo(String titulo) {
        FileChooser fc = new FileChooser();
        fc.setTitle(titulo);
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Mapa de LED Setup", "*.ledmapa"));
        return fc;
    }

    @FXML
    void guardarArchivo() {
        if (mapa.revisar().ruta().isEmpty()) {
            return;
        }
        FileChooser fc = elegirArchivo("Guardar mapa en archivo");
        fc.setInitialFileName("mapa-" + mapa.columnas() + "x" + mapa.filas() + "-" + mapa.revisar().ruta().size() + "gab.ledmapa");
        File f = fc.showSaveDialog(raiz.getScene().getWindow());
        if (f == null) {
            return;
        }
        try {
            SeteoMano.guardarArchivo(f.toPath(), mapa);
            LOG.info("[Interfaz] Setear a mano: mapa guardado en archivo {} (no toca la tarjeta)", f.getName());
            notificador.exito("Mapa guardado en archivo. La tarjeta no se tocó.");
        } catch (IOException ex) {
            notificador.error("No se pudo guardar el archivo: " + ex.getMessage());
        }
    }

    @FXML
    void abrirArchivo() {
        File f = elegirArchivo("Abrir mapa").showOpenDialog(raiz.getScene().getWindow());
        if (f == null) {
            return;
        }
        try {
            SeteoMano.abrirArchivo(f.toPath(), mapa);
            LOG.info("[Interfaz] Setear a mano: mapa abierto desde {} (todavía no se escribió nada)", f.getName());
            notificador.info("Abierto: " + mapa.revisar().ruta().size() + " gabinetes. Revísalo y pulsa Setear.");
            cambio();
        } catch (IOException ex) {
            notificador.error(ex.getMessage());
        }
    }

    // ================================================================== vista

    private void refrescar() {
        MapaMano.Revision r = mapa.revisar();
        InfoTarjeta t = estado.tarjetaProperty().get();
        boolean raton = mapa.modo() == Modo.MOUSE;

        // lo que se setearía: lo ven también «Conectar» (comparación) y el servicio
        ResultadoPantalla res = SeteoMano.aResultado(mapa);
        estado.origenSeteoProperty().set(null);
        estado.resultadoSeteoProperty().set(res);
        plan = r.listo() && t != null ? tarjetas.planificar(res, t) : null;

        actualizando = true;
        btnAutomatico.setSelected(!raton);
        btnMouse.setSelected(raton);
        btnPuerto1.setSelected(mapa.puertoElegido() == 1);
        btnPuerto2.setSelected(mapa.puertoElegido() == 2);
        if (!txtCols.isFocused()) txtCols.setText(String.valueOf(mapa.columnas()));
        if (!txtFilas.isFocused()) txtFilas.setText(String.valueOf(mapa.filas()));
        if (!txtPw.isFocused()) txtPw.setText(String.valueOf(mapa.pxAncho()));
        if (!txtPh.isFocused()) txtPh.setText(String.valueOf(mapa.pxAlto()));
        actualizando = false;

        btnDeshacer.setDisable(!mapa.puedeDeshacer() || ocupado);
        btnReiniciar.setDisable(!mapa.tieneAlgo() || ocupado);
        btnGuardarArchivo.setDisable(r.ruta().isEmpty());
        btnTraer.setDisable(t == null || ocupado);
        btnRestaurar.setDisable(t == null || ocupado);

        // puertos: carga de cada uno (rectángulo que se escribe / 650 000 px)
        lblPuertoTitulo.setText(raton ? "Numerar en" : "Empieza en");
        long[] px = {r.px1(), r.px2()};
        int[] n = {r.n1(), r.n2()};
        for (int i = 0; i < 2; i++) {
            barraPuerto[i].setMaxWidth(40 * Math.min(1.0, px[i] / (double) MapaMano.MAX_PX_PUERTO));
            barraPuerto[i].getStyleClass().remove("mal");
            if (px[i] > MapaMano.MAX_PX_PUERTO) barraPuerto[i].getStyleClass().add("mal");
            cuentaPuerto[i].setText(String.valueOf(n[i]));
        }
        Tooltip tp = new Tooltip((raton ? "Elige el puerto y numera: lo que marques va a ese puerto"
                : "Elige en qué puerto empieza la pantalla; si se llena, sigue en el otro")
                + " (teclas 1 y 2). Cada puerto aguanta 650.000 px: P1 usa " + miles(r.px1()) + ", P2 usa "
                + miles(r.px2()) + " (el rectángulo que se escribe). Con gabinetes de " + mapa.pxAncho() + "×"
                + mapa.pxAlto() + " caben " + r.capacidad() + " en un puerto si van juntos.");
        tp.setWrapText(true);
        tp.setMaxWidth(380);
        btnPuerto1.setTooltip(tp);
        btnPuerto2.setTooltip(tp);

        for (int i = 0; i < botonesPatron.size(); i++) {
            Patron p = MapaMano.PATRONES.get(i);
            boolean activo = !raton && p.esquina() == mapa.esquina() && p.sentido() == mapa.sentido();
            Button b = botonesPatron.get(i);
            b.getStyleClass().remove("patron-activo");
            if (activo) b.getStyleClass().add("patron-activo");
            dibujarPatron((Canvas) b.getGraphic(), p, activo);
        }
        btnAutocompletar.setVisible(raton);
        btnAutocompletar.setManaged(raton);
        btnAutocompletar.setDisable(r.faltan().isEmpty() || mapa.cadenaActiva().isEmpty());
        lblPistaAuto.setVisible(!raton);
        lblPistaAuto.setManaged(!raton);

        int nv = mapa.columnas() * mapa.filas() - r.activas().size();
        lblEmisora.setText("Emisora 1 · " + r.activas().size() + (r.activas().size() == 1 ? " gabinete" : " gabinetes")
                + (r.n1() > 0 && r.n2() > 0 ? " (P1: " + r.n1() + " · P2: " + r.n2() + ")" : r.n2() > 0 ? " en P2" : " en P1")
                + (nv > 0 ? " · " + nv + (nv == 1 ? " vacío" : " vacíos") : ""));
        lblTamano.setText(mapa.columnas() * mapa.pxAncho() + "×" + mapa.filas() * mapa.pxAlto() + " px");

        lineaDeEstado(r, t, nv);
        lienzo.redibujar();
        pie();
    }

    private void lineaDeEstado(MapaMano.Revision r, InfoTarjeta t, int nv) {
        boolean raton = mapa.modo() == Modo.MOUSE;
        String tipo = "";
        String msg;
        int pa = mapa.puertoElegido();
        if (r.activas().isEmpty()) {
            tipo = "aviso";
            msg = "Todo está marcado vacío. Quita alguno con " + (raton ? "clic derecho." : "un clic.");
        } else if (r.noEntra()) {
            tipo = "aviso";
            msg = "No entra en una emisora: cada puerto aguanta 650.000 px. Con gabinetes de " + mapa.pxAncho() + "×"
                    + mapa.pxAlto() + " caben " + r.capacidad() + " por puerto si van juntos.";
        } else if (r.exceso()) {
            tipo = "aviso";
            int malo = r.px1() > MapaMano.MAX_PX_PUERTO ? 1 : 2;
            msg = "El puerto " + malo + " pasa su máximo: su rectángulo tiene " + miles(malo == 1 ? r.px1() : r.px2())
                    + " px y aguanta 650.000. Corta el cable con clic derecho y sigue en el otro puerto.";
        } else if (raton && mapa.cadenaActiva().isEmpty() && !r.ruta().isEmpty()) {
            msg = "Clic donde entra el cable del Puerto " + pa + " (será P:0" + pa + " #001).";
        } else if (raton && mapa.cadenaActiva().isEmpty()) {
            msg = "Clic donde entra el cable (será el #001), o elige una conexión rápida.";
        } else if (!r.faltan().isEmpty()) {
            tipo = "aviso";
            msg = "Siguiente " + (raton ? "P:0" + pa + " " : "") + num(mapa.cadenaActiva().size() + 1) + " · faltan "
                    + r.faltan().size() + ": numéralos, márcalos vacíos o pulsa Autocompletar.";
        } else {
            tipo = "ok";
            msg = "Completo: " + r.activas().size() + (r.activas().size() == 1 ? " gabinete" : " gabinetes")
                    + (nv > 0 ? " y " + nv + (nv == 1 ? " vacío" : " vacíos") : "") + "."
                    + (mapa.autocompletadas() > 0 ? " En plomo, " + mapa.autocompletadas() + " de Autocompletar." : "");
            if (t == null) {
                tipo = "aviso";
                msg += " Busca la tarjeta en «Conectar» para poder setear.";
            } else if (plan != null && !plan.sePuedeSetear()) {
                tipo = "error";
                msg = plan.errores().get(0).replace("el proyecto", "el mapa").replace("El proyecto", "El mapa");
            }
        }
        lblMensaje.setText(msg);
        lblMensaje.setTooltip(plan != null && plan.errores().size() > 1 ? new Tooltip(String.join("\n", plan.errores())) : null);
        lineaEstado.getStyleClass().removeAll("ok", "aviso", "error");
        if (!tipo.isEmpty()) lineaEstado.getStyleClass().add(tipo);

        List<Label> chips = new ArrayList<>();
        if (r.n1() > 0 && r.n2() > 0 && !r.exceso()) {
            chips.add(chip("Usa 2 puertos", false, mapa.modo() == Modo.AUTOMATICO
                    ? "El puerto " + r.prim() + " se llenó: desde el gabinete " + (r.nPrim() + 1) + " del cable sigue el puerto "
                    + (3 - r.prim()) + ", con su propio cable que empieza en P:0" + (3 - r.prim()) + " #001."
                    : "Cada puerto tiene su propio cable, que empieza en su #001."));
        }
        if (!r.saltos().isEmpty()) {
            chips.add(chip("Cable salta " + r.saltos().size() + "×", true, r.saltos().stream()
                    .map(i -> etiqueta(r, i - 1) + " → " + etiqueta(r, i)).collect(Collectors.joining(", "))
                    + ": no están uno al lado del otro. Comprueba que el cable real vaya así."));
        }
        if (mapa.columnas() * mapa.pxAncho() > 1920 || mapa.filas() * mapa.pxAlto() > 1080) {
            chips.add(chip("Más grande que Full HD", true, "La pantalla mide " + lblTamano.getText()
                    + ". Si el video de la PC es 1920×1080, una parte se verá negra."));
        }
        if (!r.bordes().isEmpty()) {
            chips.add(chip("Borde vacío", false, String.join(", ", r.bordes()) + " entera vacía: puedes achicar la cuadrícula."));
        }
        boxChips.getChildren().setAll(chips);
    }

    private static Label chip(String texto, boolean aviso, String ayuda) {
        Label l = new Label(texto);
        l.getStyleClass().add("chip-mano");
        if (aviso) l.getStyleClass().add("aviso");
        Tooltip t = new Tooltip(ayuda);
        t.setWrapText(true);
        t.setMaxWidth(360);
        t.setShowDelay(Duration.millis(200));
        l.setTooltip(t);
        l.setMinWidth(Region.USE_PREF_SIZE);
        return l;
    }

    private static String etiqueta(MapaMano.Revision r, int i) {
        return "P:0" + r.puertoDe(i) + " " + num(r.ordenEnPuerto(i));
    }

    private static void dibujarPatron(Canvas c, Patron p, boolean activo) {
        GraphicsContext g = c.getGraphicsContext2D();
        g.clearRect(0, 0, 24, 24);
        List<Celda> o = MapaMano.orden(3, 3, p.esquina(), p.sentido());
        Color col = activo ? Color.web("#2f9bff") : Color.web("#c9d6e3");
        g.setStroke(col);
        g.setLineWidth(1.8);
        g.setLineJoin(StrokeLineJoin.ROUND);
        g.setLineCap(StrokeLineCap.ROUND);
        g.beginPath();
        for (int i = 0; i < o.size(); i++) {
            double x = 4 + o.get(i).c() * 8;
            double y = 4 + o.get(i).f() * 8;
            if (i == 0) g.moveTo(x, y); else g.lineTo(x, y);
        }
        g.stroke();
        g.setFill(col);
        g.fillOval(4 + o.get(0).c() * 8 - 2.8, 4 + o.get(0).f() * 8 - 2.8, 5.6, 5.6);
    }

    /** La barra de pasos de abajo. */
    private void pie() {
        if (actualizando) {
            return;
        }
        boolean listo = mapa.revisar().listo() && plan != null && plan.sePuedeSetear();
        boolean noProbado = plan != null && plan.sePuedeSetear() && !plan.probado();
        chkNoProbado.setVisible(noProbado && fase == Fase.EDITAR);
        chkNoProbado.setManaged(noProbado && fase == Fase.EDITAR);
        boolean leidoOk = fase == Fase.LEIDO && lectura != null && lectura.stream().allMatch(SeteoMano.Comprobacion::ok);
        boolean leidoMal = fase == Fase.LEIDO && !leidoOk;
        boolean puedeSetear = listo && (plan.probado() || chkNoProbado.isSelected()) && (fase == Fase.EDITAR || leidoMal);

        btnSetear.setText((fase == Fase.EDITAR ? "1" : "✓") + "  Setear");
        btnSetear.setDisable(ocupado || !puedeSetear);
        btnComprobar.setText(leyendo ? "Leyendo…" : (leidoOk || fase == Fase.GUARDADO || fase == Fase.SIN_RESPUESTA ? "✓" : "2")
                + "  Leer y comprobar");
        btnComprobar.setDisable(ocupado || !(fase == Fase.RAM || fase == Fase.LEIDO));
        chkVisto.setDisable(ocupado || !leidoOk || guardarIntentado);
        btnGuardar.setText((fase == Fase.GUARDADO ? "✓" : "3") + "  Guardar en el procesador");
        btnGuardar.setDisable(ocupado || !leidoOk || !chkVisto.isSelected() || guardarIntentado);

        for (Button b : List.of(btnSetear, btnComprobar, btnGuardar)) {
            b.getStyleClass().removeAll("accent", "hecho");
        }
        if (fase == Fase.EDITAR || leidoMal) btnSetear.getStyleClass().add("accent");
        else btnSetear.getStyleClass().add("hecho");
        if (fase == Fase.RAM) btnComprobar.getStyleClass().add("accent");
        if (leidoOk || fase == Fase.GUARDADO || fase == Fase.SIN_RESPUESTA) btnComprobar.getStyleClass().add("hecho");
        if (leidoOk && chkVisto.isSelected() && !guardarIntentado) btnGuardar.getStyleClass().add("accent");
        if (fase == Fase.GUARDADO) btnGuardar.getStyleClass().add("hecho");
        progreso.setVisible(ocupado);
        progreso.setManaged(ocupado);
        estado.ramSinGuardarProperty().set(planAplicado != null && fase != Fase.GUARDADO);
    }

    private void resultado(String texto, String tipo, String titulo, String nota) {
        btnResultado.setText(texto);
        btnResultado.getStyleClass().removeAll("ok", "aviso", "error");
        btnResultado.getStyleClass().add(tipo);
        btnResultado.setVisible(true);
        btnResultado.setManaged(true);
        tituloResultado = titulo;
        notaResultado = nota;
    }

    @FXML
    void verDetalles() {
        boolean ver = !panelDetalles.isVisible();
        lblDetallesTitulo.setText(tituloResultado);
        lblNotaDetalles.setText(notaResultado);
        lblNotaDetalles.setVisible(!notaResultado.isEmpty());
        lblNotaDetalles.setManaged(!notaResultado.isEmpty());
        boxComprobacion.getChildren().clear();
        if (lectura != null && fase == Fase.LEIDO) {
            for (SeteoMano.Comprobacion c : lectura) {
                Label l = new Label(c.texto(), new FontIcon(c.ok() ? Feather.CHECK : Feather.X));
                l.setWrapText(true);
                l.getStyleClass().addAll("linea-comprobacion", c.ok() ? "si" : "no");
                boxComprobacion.getChildren().add(l);
            }
        }
        panelDetalles.setVisible(ver);
        panelDetalles.setManaged(ver);
    }

    @FXML
    void cerrarDetalles() {
        panelDetalles.setVisible(false);
        panelDetalles.setManaged(false);
    }

    // ================================================================== tarjeta

    @FXML
    void setear() {
        InfoTarjeta t = estado.tarjetaProperty().get();
        MapaMano.Revision r = mapa.revisar();
        if (t == null || plan == null || btnSetear.isDisabled()) {
            if (!r.listo()) {
                notificador.info(r.exceso() ? "Pasa el máximo de 650.000 px por puerto."
                        : "Faltan " + r.faltan().size() + " gabinetes: numéralos o márcalos vacíos.");
            }
            return;
        }
        PlanSeteo elegido = plan;
        String[] lineas = elegido.describir().split("\n");
        String detalle = lineas.length > 18
                ? String.join("\n", Arrays.copyOf(lineas, 16)) + "\n   … (" + (lineas.length - 16) + " líneas más)"
                : String.join("\n", lineas);
        int nv = mapa.columnas() * mapa.filas() - r.activas().size();
        String texto = "Se escribirá en " + t.nombre() + " (" + t.puertoSerie() + "), solo en RAM:\n" + elegido.resumen()
                + "\n\n" + detalle
                + (nv > 0 ? "\nVacíos (sin receptora): " + nv : "")
                + "\n\nAntes se guarda un respaldo en " + tarjetas.carpetaRespaldos() + "."
                + "\nNo se toca el brillo, ni el firmware, ni se hace reset de fábrica."
                + "\nTodavía NO se guarda en la tarjeta. Después: «Leer y comprobar»."
                + (elegido.probado() ? "" : "\n\nATENCIÓN: configuración NO probada en hardware real.");
        LOG.info("[Interfaz] Setear a mano: botón Setear pulsado; se muestra la confirmación");
        if (!notificador.confirmar("¿Setear la tarjeta?", texto)) {
            LOG.info("[Interfaz] Setear a mano: cancelado por el usuario, no se escribió nada");
            return;
        }
        LOG.info("[Interfaz] Setear a mano: confirmado por el usuario ({} receptoras, P1 {}, P2 {})",
                elegido.totalReceptoras(), r.n1(), r.n2());
        boolean permitir = chkNoProbado.isSelected();
        ejecutar("Seteando en RAM…", log -> tarjetas.setear(t.puertoSerie(), elegido, false, permitir, log), res -> {
            if (res.correcto()) {
                fase = Fase.RAM;
                planAplicado = elegido;
                respaldoAplicado = res.respaldo();
                lectura = null;
                guardarIntentado = false;
                chkVisto.setSelected(false);
                btnResultado.setVisible(false);
                btnResultado.setManaged(false);
                notificador.exito("Aplicado en RAM. Ahora: Leer y comprobar.");
            } else {
                resultado("✗ No se pudo setear", "error", "No se pudo setear",
                        res.mensaje() + (res.revertido() ? " La app volvió al respaldo: la pantalla quedó como estaba." : ""));
            }
        });
    }

    @FXML
    void comprobar() {
        InfoTarjeta t = estado.tarjetaProperty().get();
        if (t == null || planAplicado == null || btnComprobar.isDisabled()) {
            return;
        }
        LOG.info("[Interfaz] Setear a mano: Leer y comprobar (solo lectura: descubrimiento 0x01000000 = 00 y lectura)");
        PlanSeteo aplicado = planAplicado;
        leyendo = true;
        ocupado = true;
        pie();
        mostrarRegistro("Leyendo la tarjeta (solo lectura)…");
        Consumer<String> log = m -> Platform.runLater(() -> txtRegistro.appendText(m + "\n"));
        Task<InfoTarjeta> tarea = new Task<>() {
            @Override
            protected InfoTarjeta call() {
                return tarjetas.buscar(t.puertoSerie(), log);
            }
        };
        tarea.setOnSucceeded(e -> {
            leyendo = false;
            ocupado = false;
            lectura = SeteoMano.comparar(aplicado, tarea.getValue());
            fase = Fase.LEIDO;
            chkVisto.setSelected(false);
            boolean ok = lectura.stream().allMatch(SeteoMano.Comprobacion::ok);
            LOG.info("[Interfaz] Leer y comprobar: {}", ok ? "igual a lo seteado" : "NO coincide con lo seteado");
            lectura.forEach(c -> txtRegistro.appendText((c.ok() ? "✔ " : "✖ ") + c.texto() + "\n"));
            if (ok) {
                resultado("✓ Tarjeta ordenada, igual a lo seteado", "ok", "La tarjeta está ordenada",
                        "La tarjeta no puede ver el LED: mira tú que cada número esté derecho y en su lugar, y marca la casilla para guardar.");
            } else {
                resultado("✗ La tarjeta no está como la seteaste: no guardes", "error", "La tarjeta no está como la seteaste",
                        "No guardes. Corrige el mapa y vuelve a Setear, o apaga y prende la pantalla para volver a lo que ya estaba guardado.");
            }
            refrescar();
        });
        tarea.setOnFailed(e -> {
            leyendo = false;
            ocupado = false;
            String msg = tarea.getException().getMessage();
            LOG.warn("[Interfaz] Leer y comprobar falló: {}", msg);
            txtRegistro.appendText("✖ " + msg + "\n");
            notificador.error(msg);
            refrescar();
        });
        Thread hilo = new Thread(tarea, "comprobar-tarjeta");
        hilo.setDaemon(true);
        hilo.start();
    }

    @FXML
    void guardar() {
        InfoTarjeta t = estado.tarjetaProperty().get();
        if (t == null || planAplicado == null || btnGuardar.isDisabled()) {
            return;
        }
        LOG.info("[Interfaz] Setear a mano: botón Guardar pulsado; se muestra la confirmación");
        if (!notificador.confirmar("¿Guardar en el procesador?",
                "Se guardará en la memoria de la emisora y de las receptoras, para que quede al apagar, esto"
                        + " (comprobado con «Leer y comprobar»):\n\n" + planAplicado.describir() + "\n\n"
                        + "Una sola vez. La emisora puede tardar en responder (se espera hasta 5 s). Si no confirma, NO se"
                        + " repite: apaga y prende la pantalla y pulsa Actualizar en «Conectar» para comprobarlo.")) {
            LOG.info("[Interfaz] Setear a mano: Guardar cancelado por el usuario, no se guardó nada");
            return;
        }
        LOG.info("[Interfaz] Setear a mano: Guardar confirmado por el usuario");
        guardarIntentado = true;
        PlanSeteo p = planAplicado;
        ejecutar("Guardando…", log -> tarjetas.guardar(t.puertoSerie(), p, respaldoAplicado, log), res -> {
            if (res.correcto() && Boolean.TRUE.equals(res.guardadoEmisora()) && !res.mensaje().contains("INCIERTO")) {
                fase = Fase.GUARDADO;
                planAplicado = null;
                resultado("✓ Guardado en el procesador", "ok", "Guardado", res.mensaje());
                notificador.exito("Guardado en el procesador.");
            } else if (res.correcto()) {
                fase = Fase.SIN_RESPUESTA;
                resultado("Sin respuesta al guardar: no lo repitas", "aviso", "La tarjeta no confirmó el guardado",
                        "Puede que sí se haya guardado. No lo repitas. Apaga y prende la pantalla y pulsa Actualizar en «Conectar».");
            } else {
                fase = Fase.FALLO_GUARDAR;
                resultado("✗ No se guardó", "error", "No se guardó", res.mensaje());
            }
        });
    }

    @FXML
    void restaurar() {
        InfoTarjeta t = estado.tarjetaProperty().get();
        if (t == null) {
            return;
        }
        FileChooser fc = new FileChooser();
        fc.setTitle("Elegir respaldo de la tarjeta");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Respaldo de LED Setup", "*.properties"));
        File carpeta = tarjetas.carpetaRespaldos().toFile();
        if (carpeta.isDirectory()) {
            fc.setInitialDirectory(carpeta);
        }
        LOG.info("[Interfaz] Setear a mano: botón Restaurar respaldo pulsado");
        File archivo = fc.showOpenDialog(raiz.getScene().getWindow());
        if (archivo == null || !notificador.confirmar("¿Restaurar respaldo?",
                "Se volverán a escribir las áreas de puerto, posiciones y cargas de " + archivo.getName()
                        + ". Antes se hace un respaldo del estado actual. Solo RAM: no se guarda en la tarjeta hasta que pulses Guardar.")) {
            LOG.info("[Interfaz] Restaurar cancelado por el usuario: no se escribió nada");
            return;
        }
        LOG.info("[Interfaz] Restaurar confirmado por el usuario: {}", archivo.getName());
        ejecutar("Restaurando…", log -> tarjetas.restaurar(t.puertoSerie(), archivo.toPath(), false, log), res -> {
            if (res.correcto()) {
                fase = Fase.RAM;
                planAplicado = TarjetaNovastarService.planDesde(RespaldoTarjeta.leer(archivo.toPath()));
                respaldoAplicado = res.respaldo();
                lectura = null;
                guardarIntentado = false;
                chkVisto.setSelected(false);
                btnResultado.setVisible(false);
                btnResultado.setManaged(false);
                notificador.info("Respaldo restaurado en RAM. Si quieres dejarlo fijo: Leer y comprobar, y después Guardar.");
            } else {
                resultado("✗ No se pudo restaurar", "error", "No se pudo restaurar", res.mensaje());
            }
        });
    }

    @FXML
    void abrirRegistro() {
        abrirCarpeta(Path.of(archivoRegistro).toAbsolutePath().getParent());
    }

    @FXML
    void abrirRespaldos() {
        abrirCarpeta(tarjetas.carpetaRespaldos());
    }

    private void abrirCarpeta(Path carpeta) {
        try {
            Files.createDirectories(carpeta);
            abridor.abrir(carpeta.toFile());
        } catch (Exception e) {
            notificador.error("No se pudo abrir " + carpeta + ": " + e.getMessage());
        }
    }

    private void mostrarRegistro(String titulo) {
        txtRegistro.setText(titulo + "\n");
    }

    private void ejecutar(String titulo, Function<Consumer<String>, ResultadoSeteo> trabajo, Consumer<ResultadoSeteo> alTerminar) {
        ocupado = true;
        refrescar();
        mostrarRegistro(titulo);
        Consumer<String> log = m -> Platform.runLater(() -> txtRegistro.appendText(m + "\n"));
        Task<ResultadoSeteo> tarea = new Task<>() {
            @Override
            protected ResultadoSeteo call() {
                return trabajo.apply(log);
            }
        };
        tarea.setOnSucceeded(e -> {
            ResultadoSeteo r = tarea.getValue();
            ocupado = false;
            LOG.info("[Interfaz] {} terminó: {} - {}", titulo, r.correcto() ? "CORRECTO" : "NO CORRECTO", r.mensaje());
            txtRegistro.appendText((r.correcto() ? "✔ " : "✖ ") + r.mensaje() + "\n");
            if (r.respaldo() != null) {
                txtRegistro.appendText("Respaldo: " + r.respaldo().toAbsolutePath() + "\n");
            }
            if (!r.correcto()) {
                notificador.error(r.mensaje());
            }
            alTerminar.accept(r);
            refrescar();
        });
        tarea.setOnFailed(e -> {
            ocupado = false;
            String msg = tarea.getException().getMessage();
            LOG.warn("[Interfaz] {} falló: {}", titulo, msg);
            txtRegistro.appendText("✖ " + msg + "\n");
            notificador.error(msg);
            resultado("✗ " + titulo.replace("…", "") + " falló", "error", "Algo falló", msg);
            refrescar();
        });
        Thread hilo = new Thread(tarea, "tarjeta-novastar");
        hilo.setDaemon(true);
        hilo.start();
    }

    private static String num(int n) {
        return String.format("#%03d", n);
    }

    private static String miles(long n) {
        return String.format("%,d", n).replace(',', '.');
    }

    /** Para las pruebas de interfaz. */
    MapaMano mapa() {
        return mapa;
    }

    Fase fase() {
        return fase;
    }
}
