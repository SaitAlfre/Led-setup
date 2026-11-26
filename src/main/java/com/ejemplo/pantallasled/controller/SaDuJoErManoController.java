package com.ejemplo.pantallasled.controller;

import com.ejemplo.pantallasled.mano.SaDuJoErLienzoMano;
import com.ejemplo.pantallasled.mano.SaDuJoErMapaMano;
import com.ejemplo.pantallasled.mano.SaDuJoErMapaMano.SaDuJoErCelda;
import com.ejemplo.pantallasled.mano.SaDuJoErMapaMano.SaDuJoErModo;
import com.ejemplo.pantallasled.mano.SaDuJoErMapaMano.SaDuJoErPatron;
import com.ejemplo.pantallasled.mano.SaDuJoErSeteoMano;
import com.ejemplo.pantallasled.model.SaDuJoErEsquina;
import com.ejemplo.pantallasled.model.SaDuJoErResultadoPantalla;
import com.ejemplo.pantallasled.model.SaDuJoErSentidoCableado;
import com.ejemplo.pantallasled.service.SaDuJoErTarjetaNovastarService;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErInfoTarjeta;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErPlanSeteo;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErRespaldoTarjeta;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErResultadoSeteo;
import com.ejemplo.pantallasled.ui.SaDuJoErAbridorArchivos;
import com.ejemplo.pantallasled.ui.SaDuJoErEstadoSesion;
import com.ejemplo.pantallasled.ui.SaDuJoErNotificador;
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
public class SaDuJoErManoController {

    private static final Logger LOG = LoggerFactory.getLogger(SaDuJoErManoController.class);

    private static final Map<SaDuJoErEsquina, String> NOMBRE_ESQ = Map.of(
            SaDuJoErEsquina.ARRIBA_IZQUIERDA, "arriba izquierda", SaDuJoErEsquina.ARRIBA_DERECHA, "arriba derecha",
            SaDuJoErEsquina.ABAJO_IZQUIERDA, "abajo izquierda", SaDuJoErEsquina.ABAJO_DERECHA, "abajo derecha");

    /** En qué paso está el mapa respecto de la tarjeta. */
    enum SaDuJoErFase { EDITAR, RAM, LEIDO, GUARDADO, SIN_RESPUESTA, FALLO_GUARDAR }

    private enum SaDuJoErArrastre { NUMERAR, MARCAR_VACIO, QUITAR_VACIO }

    private final SaDuJoErTarjetaNovastarService tarjetas;
    private final SaDuJoErEstadoSesion estado;
    private final SaDuJoErNotificador notificador;
    private final SaDuJoErAbridorArchivos abridor;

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
    @FXML private SaDuJoErLienzoMano lienzo;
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

    private final SaDuJoErMapaMano mapa = new SaDuJoErMapaMano();
    private final List<Button> botonesPatron = new ArrayList<>();
    private final Label[] cuentaPuerto = new Label[2];
    private final Region[] barraPuerto = new Region[2];

    private SaDuJoErFase fase = SaDuJoErFase.EDITAR;
    private SaDuJoErPlanSeteo plan;
    /** Lo que se escribió en RAM (el plan, o el respaldo restaurado) y su respaldo. */
    private SaDuJoErPlanSeteo planAplicado;
    private Path respaldoAplicado;
    private List<SaDuJoErSeteoMano.SaDuJoErComprobacion> lectura;
    private boolean ocupado;
    private boolean leyendo;
    /** Guardar se intenta una sola vez por cada seteo: si no hay respuesta, no se repite. */
    private boolean guardarIntentado;
    /** true en cuanto el usuario cambió algo del mapa (ya no se llena solo con lo que leyó Buscar). */
    private boolean tocado;
    private SaDuJoErArrastre arrastre;
    private boolean actualizando;
    private String tituloResultado = "";
    private String notaResultado = "";
    /** Se crea en initialize(): crear controles en el constructor rompe el contexto de Spring sin JavaFX (pruebas). */
    private Tooltip ayuda;

    // ================================================================== armado

    @FXML
    public void initialize() {
        ToggleGroup saDuJoErModo = new ToggleGroup();
        btnAutomatico.setToggleGroup(saDuJoErModo);
        btnMouse.setToggleGroup(saDuJoErModo);
        ToggleGroup saDuJoErPuertos = new ToggleGroup();
        btnPuerto1.setToggleGroup(saDuJoErPuertos);
        btnPuerto2.setToggleGroup(saDuJoErPuertos);
        btnPuerto1.setGraphic(saDuJoErGraficoPuerto(0));
        btnPuerto2.setGraphic(saDuJoErGraficoPuerto(1));

        for (SaDuJoErPatron saDuJoErP : SaDuJoErMapaMano.PATRONES) {
            Button saDuJoErB = new Button();
            saDuJoErB.getStyleClass().addAll("flat", "boton-patron");
            saDuJoErB.setGraphic(new Canvas(24, 24));
            String saDuJoErTexto = "Entra " + NOMBRE_ESQ.get(saDuJoErP.esquina()) + ", "
                    + (saDuJoErP.sentido() == SaDuJoErSentidoCableado.VERTICAL ? "por columnas" : "por filas");
            saDuJoErB.setTooltip(new Tooltip(saDuJoErTexto));
            saDuJoErB.setAccessibleText(saDuJoErTexto);
            saDuJoErB.setOnAction(saDuJoErE -> saDuJoErPatron(saDuJoErP, saDuJoErTexto));
            botonesPatron.add(saDuJoErB);
        }
        boxPatrones.getChildren().setAll(botonesPatron);

        for (TextField saDuJoErT : List.of(txtCols, txtFilas, txtPw, txtPh)) {
            // sin flechitas: solo dígitos; se aplica al pulsar Enter o al salir del campo
            saDuJoErT.setTextFormatter(new TextFormatter<String>(saDuJoErC -> saDuJoErC.getControlNewText().matches("\\d{0,4}") ? saDuJoErC : null));
            saDuJoErT.setOnAction(saDuJoErE -> saDuJoErAplicarTamano());
            saDuJoErT.focusedProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErF) -> {
                if (!saDuJoErF) {
                    saDuJoErAplicarTamano();
                }
            });
        }
        chkXY.selectedProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErB) -> lienzo.saDuJoErSetDetalles(saDuJoErB));
        chkVisto.selectedProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErB) -> saDuJoErPie());
        chkNoProbado.selectedProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErB) -> saDuJoErPie());

        lienzo.saDuJoErSetMapa(mapa);
        lienzo.setFocusTraversable(true);
        lienzo.addEventHandler(MouseEvent.MOUSE_PRESSED, this::saDuJoErPresionar);
        lienzo.addEventHandler(MouseEvent.MOUSE_DRAGGED, this::saDuJoErArrastrar);
        lienzo.addEventHandler(MouseEvent.MOUSE_RELEASED, this::saDuJoErSoltar);

        ayuda = new Tooltip();
        ayuda.setWrapText(true);
        ayuda.setMaxWidth(360);
        ayuda.setShowDuration(Duration.seconds(20));
        ayuda.setAutoHide(true);

        raiz.sceneProperty().addListener((saDuJoErO, saDuJoErAntes, saDuJoErAhora) -> {
            if (saDuJoErAntes != null) {
                saDuJoErAntes.removeEventFilter(KeyEvent.KEY_PRESSED, this::saDuJoErTecla);
            }
            if (saDuJoErAhora != null) {
                saDuJoErAhora.addEventFilter(KeyEvent.KEY_PRESSED, this::saDuJoErTecla);
            }
        });

        estado.saDuJoErTarjetaProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErT) -> saDuJoErTarjetaCambio(saDuJoErT));
        saDuJoErTarjetaCambio(estado.saDuJoErTarjetaProperty().get());
    }

    private HBox saDuJoErGraficoPuerto(int saDuJoErI) {
        Region saDuJoErFondo = new Region();
        saDuJoErFondo.getStyleClass().add("barra-puerto");
        Region saDuJoErLleno = new Region();
        saDuJoErLleno.getStyleClass().add("barra-puerto-lleno");
        saDuJoErLleno.setMaxWidth(0);
        StackPane saDuJoErBarra = new StackPane(saDuJoErFondo, saDuJoErLleno);
        StackPane.setAlignment(saDuJoErLleno, Pos.CENTER_LEFT);
        saDuJoErBarra.setMinSize(40, 6);
        saDuJoErBarra.setPrefSize(40, 6);
        saDuJoErBarra.setMaxSize(40, 6);
        barraPuerto[saDuJoErI] = saDuJoErLleno;
        cuentaPuerto[saDuJoErI] = new Label("0");
        cuentaPuerto[saDuJoErI].getStyleClass().add("mono");
        HBox saDuJoErH = new HBox(6, new Label("Puerto " + (saDuJoErI + 1)), saDuJoErBarra, cuentaPuerto[saDuJoErI]);
        saDuJoErH.setAlignment(Pos.CENTER_LEFT);
        return saDuJoErH;
    }

    private void saDuJoErTarjetaCambio(SaDuJoErInfoTarjeta saDuJoErT) {
        // otra lectura en «Conectar»: lo que estaba en RAM ya no se puede asegurar desde aquí
        if (fase != SaDuJoErFase.EDITAR) {
            saDuJoErVolverAEditar();
        }
        if (saDuJoErT != null && !tocado) {
            saDuJoErT.detalle().stream().flatMap(saDuJoErP -> saDuJoErP.receptoras().stream()).findFirst()
                    .ifPresent(saDuJoErR -> mapa.saDuJoErTraer(saDuJoErT.saDuJoErTotalReceptoras(), saDuJoErR.ancho(), saDuJoErR.alto()));
        }
        saDuJoErRefrescar();
    }

    // ================================================================== mapa

    /** Después de cada cambio del dibujo: lo que estaba seteado ya no corresponde. */
    private void saDuJoErCambio() {
        tocado = true;
        if (fase != SaDuJoErFase.EDITAR) {
            saDuJoErVolverAEditar();
        }
        saDuJoErRefrescar();
    }

    private void saDuJoErVolverAEditar() {
        fase = SaDuJoErFase.EDITAR;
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

    private void saDuJoErAplicarTamano() {
        if (actualizando) {
            return;
        }
        int saDuJoErC = saDuJoErLeer(txtCols, mapa.saDuJoErColumnas());
        int saDuJoErF = saDuJoErLeer(txtFilas, mapa.saDuJoErFilas());
        int saDuJoErW = saDuJoErLeer(txtPw, mapa.saDuJoErPxAncho());
        int saDuJoErH = saDuJoErLeer(txtPh, mapa.saDuJoErPxAlto());
        if (saDuJoErC != mapa.saDuJoErColumnas() || saDuJoErF != mapa.saDuJoErFilas() || saDuJoErW != mapa.saDuJoErPxAncho() || saDuJoErH != mapa.saDuJoErPxAlto()) {
            mapa.saDuJoErTamano(saDuJoErC, saDuJoErF, saDuJoErW, saDuJoErH);
            LOG.info("[Interfaz] Setear a mano: tamaño {}×{} gabinetes de {}×{} px", mapa.saDuJoErColumnas(), mapa.saDuJoErFilas(),
                    mapa.saDuJoErPxAncho(), mapa.saDuJoErPxAlto());
            saDuJoErCambio();
        } else {
            saDuJoErRefrescar();     // vuelve a poner el número válido si se borró o se pasó del rango
        }
    }

    private static int saDuJoErLeer(TextField saDuJoErT, int saDuJoErAntes) {
        try {
            return Integer.parseInt(saDuJoErT.getText().trim());
        } catch (NumberFormatException saDuJoErE) {
            return saDuJoErAntes;
        }
    }

    @FXML
    void saDuJoErModoAutomatico() {
        mapa.saDuJoErModo(SaDuJoErModo.AUTOMATICO);
        saDuJoErCambio();
    }

    @FXML
    void saDuJoErModoMouse() {
        mapa.saDuJoErModo(SaDuJoErModo.MOUSE);
        saDuJoErCambio();
    }

    @FXML
    void saDuJoErPuerto1() {
        saDuJoErElegirPuerto(1);
    }

    @FXML
    void saDuJoErPuerto2() {
        saDuJoErElegirPuerto(2);
    }

    private void saDuJoErElegirPuerto(int saDuJoErN) {
        if (mapa.saDuJoErPuertoElegido() == saDuJoErN) {
            saDuJoErRefrescar();
            return;
        }
        mapa.saDuJoErElegirPuerto(saDuJoErN);
        if (mapa.saDuJoErModo() == SaDuJoErModo.AUTOMATICO) {
            notificador.saDuJoErInfo("La pantalla empieza en el puerto " + saDuJoErN + "; si se llena, sigue en el " + (3 - saDuJoErN) + ".");
        } else {
            int saDuJoErHay = mapa.saDuJoErCadenaActiva().size();
            notificador.saDuJoErInfo(saDuJoErHay > 0 ? "Puerto " + saDuJoErN + ": sigues desde P:0" + saDuJoErN + " " + saDuJoErNum(saDuJoErHay) + "."
                    : "Puerto " + saDuJoErN + ": clic donde entra su cable (P:0" + saDuJoErN + " #001).");
        }
        saDuJoErCambio();
    }

    private void saDuJoErPatron(SaDuJoErPatron saDuJoErP, String saDuJoErTexto) {
        int saDuJoErPasan = mapa.saDuJoErPatron(saDuJoErP);
        if (mapa.saDuJoErModo() == SaDuJoErModo.MOUSE) {
            notificador.saDuJoErInfo("Conexión rápida: " + saDuJoErTexto.substring(0, 1).toLowerCase() + saDuJoErTexto.substring(1) + "."
                    + (saDuJoErPasan > 0 ? " El puerto 1 se llenó: " + saDuJoErPasan + " siguen en el puerto 2." : ""));
        }
        saDuJoErCambio();
    }

    @FXML
    void saDuJoErAutocompletar() {
        if (mapa.saDuJoErModo() != SaDuJoErModo.MOUSE) {
            return;
        }
        if (mapa.saDuJoErCadenaActiva().isEmpty()) {
            notificador.saDuJoErInfo("Primero haz clic donde entra el cable, o elige una Conexión rápida.");
            return;
        }
        int[] saDuJoErR = mapa.saDuJoErAutocompletar();
        if (saDuJoErR == null) {
            notificador.saDuJoErInfo("Ya están todos numerados.");
            return;
        }
        LOG.info("[Interfaz] Setear a mano: Autocompletar agregó {}", saDuJoErR[0]);
        notificador.saDuJoErInfo("Autocompletado: se agregaron " + saDuJoErR[0] + "."
                + (saDuJoErR[1] > 0 ? " El puerto 1 se llenó: " + saDuJoErR[1] + " siguen en el puerto 2." : "")
                + " Revisa que siga el cable real.");
        saDuJoErCambio();
    }

    @FXML
    void saDuJoErDeshacer() {
        if (mapa.saDuJoErDeshacer()) {
            saDuJoErCambio();
        }
    }

    @FXML
    void saDuJoErReiniciar() {
        if (mapa.saDuJoErTieneAlgo()) {
            mapa.saDuJoErReiniciar();
            saDuJoErCambio();
        }
    }

    @FXML
    void saDuJoErTraer() {
        SaDuJoErInfoTarjeta saDuJoErT = estado.saDuJoErTarjetaProperty().get();
        var saDuJoErPrimera = saDuJoErT == null ? null : saDuJoErT.detalle().stream().flatMap(saDuJoErP -> saDuJoErP.receptoras().stream()).findFirst().orElse(null);
        if (saDuJoErPrimera == null) {
            notificador.saDuJoErInfo("Primero busca la tarjeta en «Conectar».");
            return;
        }
        mapa.saDuJoErTraer(saDuJoErT.saDuJoErTotalReceptoras(), saDuJoErPrimera.ancho(), saDuJoErPrimera.alto());
        LOG.info("[Interfaz] Setear a mano: traer de la tarjeta ({} receptoras de {}×{})", saDuJoErT.saDuJoErTotalReceptoras(),
                saDuJoErPrimera.ancho(), saDuJoErPrimera.alto());
        notificador.saDuJoErInfo("De la tarjeta: " + saDuJoErT.saDuJoErTotalReceptoras() + (saDuJoErT.saDuJoErTotalReceptoras() == 1 ? " gabinete" : " gabinetes")
                + " de " + saDuJoErPrimera.ancho() + "×" + saDuJoErPrimera.alto() + " px. Acomoda la forma si no es así.");
        saDuJoErCambio();
    }

    // ------------------------------------------------------------------ mouse

    private void saDuJoErPresionar(MouseEvent saDuJoErE) {
        lienzo.requestFocus();
        SaDuJoErCelda saDuJoErK = lienzo.saDuJoErCeldaEn(saDuJoErE.getX(), saDuJoErE.getY());
        if (saDuJoErK == null) {
            return;
        }
        if (saDuJoErE.getButton() == MouseButton.SECONDARY) {
            saDuJoErClicDerecho(saDuJoErK);
            return;
        }
        if (saDuJoErE.getButton() != MouseButton.PRIMARY) {
            return;
        }
        if (mapa.saDuJoErModo() == SaDuJoErModo.AUTOMATICO) {
            boolean saDuJoErMarcar = !mapa.saDuJoErEsVacia(saDuJoErK);
            if (mapa.saDuJoErVacioPresionar(saDuJoErK, saDuJoErMarcar)) {
                arrastre = saDuJoErMarcar ? SaDuJoErArrastre.MARCAR_VACIO : SaDuJoErArrastre.QUITAR_VACIO;
                saDuJoErCambio();
            }
            return;
        }
        if (mapa.saDuJoErEsVacia(saDuJoErK)) {
            notificador.saDuJoErInfo("Ese lugar está vacío. Quítalo con clic derecho.");
            return;
        }
        if (mapa.saDuJoErNumerar(saDuJoErK)) {
            arrastre = SaDuJoErArrastre.NUMERAR;
            saDuJoErCambio();
        }
    }

    private void saDuJoErArrastrar(MouseEvent saDuJoErE) {
        if (arrastre == null) {
            return;
        }
        SaDuJoErCelda saDuJoErK = lienzo.saDuJoErCeldaEn(saDuJoErE.getX(), saDuJoErE.getY());
        boolean saDuJoErCambio = switch (arrastre) {
            case NUMERAR -> mapa.saDuJoErNumerarArrastrando(saDuJoErK);
            case MARCAR_VACIO -> mapa.saDuJoErVacioArrastrando(saDuJoErK, true);
            case QUITAR_VACIO -> mapa.saDuJoErVacioArrastrando(saDuJoErK, false);
        };
        if (saDuJoErCambio) {
            saDuJoErRefrescar();
        }
    }

    private void saDuJoErSoltar(MouseEvent saDuJoErE) {
        SaDuJoErArrastre saDuJoErA = arrastre;
        arrastre = null;
        if (saDuJoErA == null || saDuJoErA == SaDuJoErArrastre.NUMERAR) {
            return;
        }
        // en Automático un vacío corta el cable (es uno solo): se pasa a «Con el mouse» con el tramo que queda
        if (mapa.saDuJoErCortarSiHaceFalta()) {
            int saDuJoErHay = mapa.saDuJoErCadenaPuerto1().size() + mapa.saDuJoErCadenaPuerto2().size();
            notificador.saDuJoErInfo(saDuJoErHay > 0 ? "El cable se cortó en el vacío: llega hasta " + saDuJoErNum(saDuJoErHay)
                    + ". Sigue con el mouse o pulsa Autocompletar." : "El cable entra por un vacío: haz clic donde entra el cable.");
            LOG.info("[Interfaz] Setear a mano: un vacío cortó el cable; pasa a «Con el mouse» con {} gabinetes", saDuJoErHay);
        }
        saDuJoErRefrescar();
    }

    private void saDuJoErClicDerecho(SaDuJoErCelda saDuJoErK) {
        if (mapa.saDuJoErModo() == SaDuJoErModo.AUTOMATICO) {
            if (mapa.saDuJoErEsVacia(saDuJoErK) && mapa.saDuJoErVacioPresionar(saDuJoErK, false)) {
                saDuJoErCambio();
            }
            return;
        }
        int saDuJoErAntes = mapa.saDuJoErCadenaActiva().indexOf(saDuJoErK);
        int saDuJoErQuitados = mapa.saDuJoErClicDerecho(saDuJoErK);
        if (saDuJoErQuitados > 1) {
            notificador.saDuJoErInfo(saDuJoErAntes == 0 || mapa.saDuJoErCadenaActiva().isEmpty() ? "Se borró desde el inicio: todo el recorrido de ese puerto."
                    : "Se borraron " + saDuJoErNum(mapa.saDuJoErCadenaActiva().size() + 1) + " y los " + (saDuJoErQuitados - 1) + " que seguían en el cable.");
        }
        saDuJoErCambio();
    }

    // ------------------------------------------------------------------ teclado

    private void saDuJoErTecla(KeyEvent saDuJoErE) {
        if (!saDuJoErEnPantalla() || saDuJoErE.getTarget() instanceof TextInputControl
                || (raiz.getScene() != null && raiz.getScene().getFocusOwner() instanceof TextInputControl)) {
            return;
        }
        KeyCode saDuJoErK = saDuJoErE.getCode();
        boolean saDuJoErRaton = mapa.saDuJoErModo() == SaDuJoErModo.MOUSE;
        if (saDuJoErE.isShortcutDown()) {
            switch (saDuJoErK) {
                case Z -> { if (!btnDeshacer.isDisabled()) saDuJoErDeshacer(); }
                case ENTER -> { if (!btnSetear.isDisabled()) saDuJoErSetear(); }
                case S -> { if (!btnGuardarArchivo.isDisabled()) saDuJoErGuardarArchivo(); }
                case O -> saDuJoErAbrirArchivo();
                default -> { return; }
            }
            saDuJoErE.consume();
            return;
        }
        if (saDuJoErE.isAltDown()) {
            return;
        }
        switch (saDuJoErK) {
            case UP, DOWN, LEFT, RIGHT -> {
                if (!saDuJoErRaton) return;
                int saDuJoErDc = saDuJoErK == KeyCode.LEFT ? -1 : saDuJoErK == KeyCode.RIGHT ? 1 : 0;
                int saDuJoErDf = saDuJoErK == KeyCode.UP ? -1 : saDuJoErK == KeyCode.DOWN ? 1 : 0;
                String saDuJoErError = mapa.saDuJoErFlecha(saDuJoErDc, saDuJoErDf);
                if (saDuJoErError != null) notificador.saDuJoErInfo(saDuJoErError); else saDuJoErCambio();
            }
            case A -> { if (saDuJoErRaton) saDuJoErAutocompletar(); else return; }
            case DIGIT1, NUMPAD1 -> saDuJoErElegirPuerto(1);
            case DIGIT2, NUMPAD2 -> saDuJoErElegirPuerto(2);
            case BACK_SPACE -> { if (saDuJoErRaton && mapa.saDuJoErQuitarUltimo()) saDuJoErCambio(); else return; }
            default -> { return; }
        }
        saDuJoErE.consume();
    }

    private boolean saDuJoErEnPantalla() {
        for (Node saDuJoErN = raiz; saDuJoErN != null; saDuJoErN = saDuJoErN.getParent()) {
            if (!saDuJoErN.isVisible()) {
                return false;
            }
        }
        return raiz.getScene() != null;
    }

    @FXML
    void saDuJoErAtajos() {
        ayuda.setText(mapa.saDuJoErModo() == SaDuJoErModo.MOUSE
                ? "Clic o arrastrar: numerar\n← ↑ → ↓: sigue desde el último\nA: autocompletar · 1 / 2: puerto\n"
                + "Clic derecho en un numerado: corta el cable ahí\nClic derecho en uno sin número: lo deja vacío (otra vez lo quita)\n"
                + "Retroceso: quita el último\nCtrl+Z: deshacer · Ctrl+Enter: setear\nCtrl+S / Ctrl+O: guardar / abrir archivo"
                : "Clic o arrastrar: marcar o quitar vacíos\n1 / 2: puerto donde empieza\n"
                + "Ctrl+Z: deshacer · Ctrl+Enter: setear\nCtrl+S / Ctrl+O: guardar / abrir archivo");
        Bounds saDuJoErB = btnAtajos.localToScreen(btnAtajos.getBoundsInLocal());
        if (saDuJoErB != null) {
            ayuda.show(btnAtajos, saDuJoErB.getMinX() - 300, saDuJoErB.getMaxY() + 4);
        }
    }

    // ------------------------------------------------------------------ archivo (no toca la tarjeta)

    private FileChooser saDuJoErElegirArchivo(String saDuJoErTitulo) {
        FileChooser saDuJoErFc = new FileChooser();
        saDuJoErFc.setTitle(saDuJoErTitulo);
        saDuJoErFc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Mapa de LED Setup", "*.ledmapa"));
        return saDuJoErFc;
    }

    @FXML
    void saDuJoErGuardarArchivo() {
        if (mapa.saDuJoErRevisar().ruta().isEmpty()) {
            return;
        }
        FileChooser saDuJoErFc = saDuJoErElegirArchivo("Guardar mapa en archivo");
        saDuJoErFc.setInitialFileName("mapa-" + mapa.saDuJoErColumnas() + "x" + mapa.saDuJoErFilas() + "-" + mapa.saDuJoErRevisar().ruta().size() + "gab.ledmapa");
        File saDuJoErF = saDuJoErFc.showSaveDialog(raiz.getScene().getWindow());
        if (saDuJoErF == null) {
            return;
        }
        try {
            SaDuJoErSeteoMano.saDuJoErGuardarArchivo(saDuJoErF.toPath(), mapa);
            LOG.info("[Interfaz] Setear a mano: mapa guardado en archivo {} (no toca la tarjeta)", saDuJoErF.getName());
            notificador.saDuJoErExito("Mapa guardado en archivo. La tarjeta no se tocó.");
        } catch (IOException saDuJoErEx) {
            notificador.saDuJoErError("No se pudo guardar el archivo: " + saDuJoErEx.getMessage());
        }
    }

    @FXML
    void saDuJoErAbrirArchivo() {
        File saDuJoErF = saDuJoErElegirArchivo("Abrir mapa").showOpenDialog(raiz.getScene().getWindow());
        if (saDuJoErF == null) {
            return;
        }
        try {
            SaDuJoErSeteoMano.saDuJoErAbrirArchivo(saDuJoErF.toPath(), mapa);
            LOG.info("[Interfaz] Setear a mano: mapa abierto desde {} (todavía no se escribió nada)", saDuJoErF.getName());
            notificador.saDuJoErInfo("Abierto: " + mapa.saDuJoErRevisar().ruta().size() + " gabinetes. Revísalo y pulsa Setear.");
            saDuJoErCambio();
        } catch (IOException saDuJoErEx) {
            notificador.saDuJoErError(saDuJoErEx.getMessage());
        }
    }

    // ================================================================== vista

    private void saDuJoErRefrescar() {
        SaDuJoErMapaMano.SaDuJoErRevision saDuJoErR = mapa.saDuJoErRevisar();
        SaDuJoErInfoTarjeta saDuJoErT = estado.saDuJoErTarjetaProperty().get();
        boolean saDuJoErRaton = mapa.saDuJoErModo() == SaDuJoErModo.MOUSE;

        // lo que se setearía: lo ven también «Conectar» (comparación) y el servicio
        SaDuJoErResultadoPantalla saDuJoErRes = SaDuJoErSeteoMano.saDuJoErAResultado(mapa);
        estado.saDuJoErOrigenSeteoProperty().set(null);
        estado.saDuJoErResultadoSeteoProperty().set(saDuJoErRes);
        plan = saDuJoErR.listo() && saDuJoErT != null ? tarjetas.saDuJoErPlanificar(saDuJoErRes, saDuJoErT) : null;

        actualizando = true;
        btnAutomatico.setSelected(!saDuJoErRaton);
        btnMouse.setSelected(saDuJoErRaton);
        btnPuerto1.setSelected(mapa.saDuJoErPuertoElegido() == 1);
        btnPuerto2.setSelected(mapa.saDuJoErPuertoElegido() == 2);
        if (!txtCols.isFocused()) txtCols.setText(String.valueOf(mapa.saDuJoErColumnas()));
        if (!txtFilas.isFocused()) txtFilas.setText(String.valueOf(mapa.saDuJoErFilas()));
        if (!txtPw.isFocused()) txtPw.setText(String.valueOf(mapa.saDuJoErPxAncho()));
        if (!txtPh.isFocused()) txtPh.setText(String.valueOf(mapa.saDuJoErPxAlto()));
        actualizando = false;

        btnDeshacer.setDisable(!mapa.saDuJoErPuedeDeshacer() || ocupado);
        btnReiniciar.setDisable(!mapa.saDuJoErTieneAlgo() || ocupado);
        btnGuardarArchivo.setDisable(saDuJoErR.ruta().isEmpty());
        btnTraer.setDisable(saDuJoErT == null || ocupado);
        btnRestaurar.setDisable(saDuJoErT == null || ocupado);

        // puertos: carga de cada uno (rectángulo que se escribe / 650 000 px)
        lblPuertoTitulo.setText(saDuJoErRaton ? "Numerar en" : "Empieza en");
        long[] saDuJoErPx = {saDuJoErR.px1(), saDuJoErR.px2()};
        int[] saDuJoErN = {saDuJoErR.n1(), saDuJoErR.n2()};
        for (int saDuJoErI = 0; saDuJoErI < 2; saDuJoErI++) {
            barraPuerto[saDuJoErI].setMaxWidth(40 * Math.min(1.0, saDuJoErPx[saDuJoErI] / (double) SaDuJoErMapaMano.MAX_PX_PUERTO));
            barraPuerto[saDuJoErI].getStyleClass().remove("mal");
            if (saDuJoErPx[saDuJoErI] > SaDuJoErMapaMano.MAX_PX_PUERTO) barraPuerto[saDuJoErI].getStyleClass().add("mal");
            cuentaPuerto[saDuJoErI].setText(String.valueOf(saDuJoErN[saDuJoErI]));
        }
        Tooltip saDuJoErTp = new Tooltip((saDuJoErRaton ? "Elige el puerto y numera: lo que marques va a ese puerto"
                : "Elige en qué puerto empieza la pantalla; si se llena, sigue en el otro")
                + " (teclas 1 y 2). Cada puerto aguanta 650.000 px: P1 usa " + saDuJoErMiles(saDuJoErR.px1()) + ", P2 usa "
                + saDuJoErMiles(saDuJoErR.px2()) + " (el rectángulo que se escribe). Con gabinetes de " + mapa.saDuJoErPxAncho() + "×"
                + mapa.saDuJoErPxAlto() + " caben " + saDuJoErR.capacidad() + " en un puerto si van juntos.");
        saDuJoErTp.setWrapText(true);
        saDuJoErTp.setMaxWidth(380);
        btnPuerto1.setTooltip(saDuJoErTp);
        btnPuerto2.setTooltip(saDuJoErTp);

        for (int saDuJoErI = 0; saDuJoErI < botonesPatron.size(); saDuJoErI++) {
            SaDuJoErPatron saDuJoErP = SaDuJoErMapaMano.PATRONES.get(saDuJoErI);
            boolean saDuJoErActivo = !saDuJoErRaton && saDuJoErP.esquina() == mapa.saDuJoErEsquina() && saDuJoErP.sentido() == mapa.saDuJoErSentido();
            Button saDuJoErB = botonesPatron.get(saDuJoErI);
            saDuJoErB.getStyleClass().remove("patron-activo");
            if (saDuJoErActivo) saDuJoErB.getStyleClass().add("patron-activo");
            saDuJoErDibujarPatron((Canvas) saDuJoErB.getGraphic(), saDuJoErP, saDuJoErActivo);
        }
        btnAutocompletar.setVisible(saDuJoErRaton);
        btnAutocompletar.setManaged(saDuJoErRaton);
        btnAutocompletar.setDisable(saDuJoErR.faltan().isEmpty() || mapa.saDuJoErCadenaActiva().isEmpty());
        lblPistaAuto.setVisible(!saDuJoErRaton);
        lblPistaAuto.setManaged(!saDuJoErRaton);

        int saDuJoErNv = mapa.saDuJoErColumnas() * mapa.saDuJoErFilas() - saDuJoErR.activas().size();
        lblEmisora.setText("Emisora 1 · " + saDuJoErR.activas().size() + (saDuJoErR.activas().size() == 1 ? " gabinete" : " gabinetes")
                + (saDuJoErR.n1() > 0 && saDuJoErR.n2() > 0 ? " (P1: " + saDuJoErR.n1() + " · P2: " + saDuJoErR.n2() + ")" : saDuJoErR.n2() > 0 ? " en P2" : " en P1")
                + (saDuJoErNv > 0 ? " · " + saDuJoErNv + (saDuJoErNv == 1 ? " vacío" : " vacíos") : ""));
        lblTamano.setText(mapa.saDuJoErColumnas() * mapa.saDuJoErPxAncho() + "×" + mapa.saDuJoErFilas() * mapa.saDuJoErPxAlto() + " px");

        saDuJoErLineaDeEstado(saDuJoErR, saDuJoErT, saDuJoErNv);
        lienzo.saDuJoErRedibujar();
        saDuJoErPie();
    }

    private void saDuJoErLineaDeEstado(SaDuJoErMapaMano.SaDuJoErRevision saDuJoErR, SaDuJoErInfoTarjeta saDuJoErT, int saDuJoErNv) {
        boolean saDuJoErRaton = mapa.saDuJoErModo() == SaDuJoErModo.MOUSE;
        String saDuJoErTipo = "";
        String saDuJoErMsg;
        int saDuJoErPa = mapa.saDuJoErPuertoElegido();
        if (saDuJoErR.activas().isEmpty()) {
            saDuJoErTipo = "aviso";
            saDuJoErMsg = "Todo está marcado vacío. Quita alguno con " + (saDuJoErRaton ? "clic derecho." : "un clic.");
        } else if (saDuJoErR.noEntra()) {
            saDuJoErTipo = "aviso";
            saDuJoErMsg = "No entra en una emisora: cada puerto aguanta 650.000 px. Con gabinetes de " + mapa.saDuJoErPxAncho() + "×"
                    + mapa.saDuJoErPxAlto() + " caben " + saDuJoErR.capacidad() + " por puerto si van juntos.";
        } else if (saDuJoErR.exceso()) {
            saDuJoErTipo = "aviso";
            int saDuJoErMalo = saDuJoErR.px1() > SaDuJoErMapaMano.MAX_PX_PUERTO ? 1 : 2;
            saDuJoErMsg = "El puerto " + saDuJoErMalo + " pasa su máximo: su rectángulo tiene " + saDuJoErMiles(saDuJoErMalo == 1 ? saDuJoErR.px1() : saDuJoErR.px2())
                    + " px y aguanta 650.000. Corta el cable con clic derecho y sigue en el otro puerto.";
        } else if (saDuJoErRaton && mapa.saDuJoErCadenaActiva().isEmpty() && !saDuJoErR.ruta().isEmpty()) {
            saDuJoErMsg = "Clic donde entra el cable del Puerto " + saDuJoErPa + " (será P:0" + saDuJoErPa + " #001).";
        } else if (saDuJoErRaton && mapa.saDuJoErCadenaActiva().isEmpty()) {
            saDuJoErMsg = "Clic donde entra el cable (será el #001), o elige una conexión rápida.";
        } else if (!saDuJoErR.faltan().isEmpty()) {
            saDuJoErTipo = "aviso";
            saDuJoErMsg = "Siguiente " + (saDuJoErRaton ? "P:0" + saDuJoErPa + " " : "") + saDuJoErNum(mapa.saDuJoErCadenaActiva().size() + 1) + " · faltan "
                    + saDuJoErR.faltan().size() + ": numéralos, márcalos vacíos o pulsa Autocompletar.";
        } else {
            saDuJoErTipo = "ok";
            saDuJoErMsg = "Completo: " + saDuJoErR.activas().size() + (saDuJoErR.activas().size() == 1 ? " gabinete" : " gabinetes")
                    + (saDuJoErNv > 0 ? " y " + saDuJoErNv + (saDuJoErNv == 1 ? " vacío" : " vacíos") : "") + "."
                    + (mapa.saDuJoErAutocompletadas() > 0 ? " En plomo, " + mapa.saDuJoErAutocompletadas() + " de Autocompletar." : "");
            if (saDuJoErT == null) {
                saDuJoErTipo = "aviso";
                saDuJoErMsg += " Busca la tarjeta en «Conectar» para poder setear.";
            } else if (plan != null && !plan.saDuJoErSePuedeSetear()) {
                saDuJoErTipo = "error";
                saDuJoErMsg = plan.errores().get(0).replace("el proyecto", "el mapa").replace("El proyecto", "El mapa");
            }
        }
        lblMensaje.setText(saDuJoErMsg);
        lblMensaje.setTooltip(plan != null && plan.errores().size() > 1 ? new Tooltip(String.join("\n", plan.errores())) : null);
        lineaEstado.getStyleClass().removeAll("ok", "aviso", "error");
        if (!saDuJoErTipo.isEmpty()) lineaEstado.getStyleClass().add(saDuJoErTipo);

        List<Label> saDuJoErChips = new ArrayList<>();
        if (saDuJoErR.n1() > 0 && saDuJoErR.n2() > 0 && !saDuJoErR.exceso()) {
            saDuJoErChips.add(saDuJoErChip("Usa 2 puertos", false, mapa.saDuJoErModo() == SaDuJoErModo.AUTOMATICO
                    ? "El puerto " + saDuJoErR.prim() + " se llenó: desde el gabinete " + (saDuJoErR.nPrim() + 1) + " del cable sigue el puerto "
                    + (3 - saDuJoErR.prim()) + ", con su propio cable que empieza en P:0" + (3 - saDuJoErR.prim()) + " #001."
                    : "Cada puerto tiene su propio cable, que empieza en su #001."));
        }
        if (!saDuJoErR.saltos().isEmpty()) {
            saDuJoErChips.add(saDuJoErChip("Cable salta " + saDuJoErR.saltos().size() + "×", true, saDuJoErR.saltos().stream()
                    .map(saDuJoErI -> saDuJoErEtiqueta(saDuJoErR, saDuJoErI - 1) + " → " + saDuJoErEtiqueta(saDuJoErR, saDuJoErI)).collect(Collectors.joining(", "))
                    + ": no están uno al lado del otro. Comprueba que el cable real vaya así."));
        }
        if (mapa.saDuJoErColumnas() * mapa.saDuJoErPxAncho() > 1920 || mapa.saDuJoErFilas() * mapa.saDuJoErPxAlto() > 1080) {
            saDuJoErChips.add(saDuJoErChip("Más grande que Full HD", true, "La pantalla mide " + lblTamano.getText()
                    + ". Si el video de la PC es 1920×1080, una parte se verá negra."));
        }
        if (!saDuJoErR.bordes().isEmpty()) {
            saDuJoErChips.add(saDuJoErChip("Borde vacío", false, String.join(", ", saDuJoErR.bordes()) + " entera vacía: puedes achicar la cuadrícula."));
        }
        boxChips.getChildren().setAll(saDuJoErChips);
    }

    private static Label saDuJoErChip(String saDuJoErTexto, boolean saDuJoErAviso, String saDuJoErAyuda) {
        Label saDuJoErL = new Label(saDuJoErTexto);
        saDuJoErL.getStyleClass().add("chip-mano");
        if (saDuJoErAviso) saDuJoErL.getStyleClass().add("aviso");
        Tooltip saDuJoErT = new Tooltip(saDuJoErAyuda);
        saDuJoErT.setWrapText(true);
        saDuJoErT.setMaxWidth(360);
        saDuJoErT.setShowDelay(Duration.millis(200));
        saDuJoErL.setTooltip(saDuJoErT);
        saDuJoErL.setMinWidth(Region.USE_PREF_SIZE);
        return saDuJoErL;
    }

    private static String saDuJoErEtiqueta(SaDuJoErMapaMano.SaDuJoErRevision saDuJoErR, int saDuJoErI) {
        return "P:0" + saDuJoErR.saDuJoErPuertoDe(saDuJoErI) + " " + saDuJoErNum(saDuJoErR.saDuJoErOrdenEnPuerto(saDuJoErI));
    }

    private static void saDuJoErDibujarPatron(Canvas saDuJoErC, SaDuJoErPatron saDuJoErP, boolean saDuJoErActivo) {
        GraphicsContext saDuJoErG = saDuJoErC.getGraphicsContext2D();
        saDuJoErG.clearRect(0, 0, 24, 24);
        List<SaDuJoErCelda> saDuJoErO = SaDuJoErMapaMano.saDuJoErOrden(3, 3, saDuJoErP.esquina(), saDuJoErP.sentido());
        Color saDuJoErCol = saDuJoErActivo ? Color.web("#2f9bff") : Color.web("#c9d6e3");
        saDuJoErG.setStroke(saDuJoErCol);
        saDuJoErG.setLineWidth(1.8);
        saDuJoErG.setLineJoin(StrokeLineJoin.ROUND);
        saDuJoErG.setLineCap(StrokeLineCap.ROUND);
        saDuJoErG.beginPath();
        for (int saDuJoErI = 0; saDuJoErI < saDuJoErO.size(); saDuJoErI++) {
            double saDuJoErX = 4 + saDuJoErO.get(saDuJoErI).c() * 8;
            double saDuJoErY = 4 + saDuJoErO.get(saDuJoErI).f() * 8;
            if (saDuJoErI == 0) saDuJoErG.moveTo(saDuJoErX, saDuJoErY); else saDuJoErG.lineTo(saDuJoErX, saDuJoErY);
        }
        saDuJoErG.stroke();
        saDuJoErG.setFill(saDuJoErCol);
        saDuJoErG.fillOval(4 + saDuJoErO.get(0).c() * 8 - 2.8, 4 + saDuJoErO.get(0).f() * 8 - 2.8, 5.6, 5.6);
    }

    /** La barra de pasos de abajo. */
    private void saDuJoErPie() {
        if (actualizando) {
            return;
        }
        boolean saDuJoErListo = mapa.saDuJoErRevisar().listo() && plan != null && plan.saDuJoErSePuedeSetear();
        boolean saDuJoErNoProbado = plan != null && plan.saDuJoErSePuedeSetear() && !plan.probado();
        chkNoProbado.setVisible(saDuJoErNoProbado && fase == SaDuJoErFase.EDITAR);
        chkNoProbado.setManaged(saDuJoErNoProbado && fase == SaDuJoErFase.EDITAR);
        boolean saDuJoErLeidoOk = fase == SaDuJoErFase.LEIDO && lectura != null && lectura.stream().allMatch(SaDuJoErSeteoMano.SaDuJoErComprobacion::ok);
        boolean saDuJoErLeidoMal = fase == SaDuJoErFase.LEIDO && !saDuJoErLeidoOk;
        boolean saDuJoErPuedeSetear = saDuJoErListo && (plan.probado() || chkNoProbado.isSelected()) && (fase == SaDuJoErFase.EDITAR || saDuJoErLeidoMal);

        btnSetear.setText((fase == SaDuJoErFase.EDITAR ? "1" : "✓") + "  Setear");
        btnSetear.setDisable(ocupado || !saDuJoErPuedeSetear);
        btnComprobar.setText(leyendo ? "Leyendo…" : (saDuJoErLeidoOk || fase == SaDuJoErFase.GUARDADO || fase == SaDuJoErFase.SIN_RESPUESTA ? "✓" : "2")
                + "  Leer y comprobar");
        btnComprobar.setDisable(ocupado || !(fase == SaDuJoErFase.RAM || fase == SaDuJoErFase.LEIDO));
        chkVisto.setDisable(ocupado || !saDuJoErLeidoOk || guardarIntentado);
        btnGuardar.setText((fase == SaDuJoErFase.GUARDADO ? "✓" : "3") + "  Guardar en el procesador");
        btnGuardar.setDisable(ocupado || !saDuJoErLeidoOk || !chkVisto.isSelected() || guardarIntentado);

        for (Button saDuJoErB : List.of(btnSetear, btnComprobar, btnGuardar)) {
            saDuJoErB.getStyleClass().removeAll("accent", "hecho");
        }
        if (fase == SaDuJoErFase.EDITAR || saDuJoErLeidoMal) btnSetear.getStyleClass().add("accent");
        else btnSetear.getStyleClass().add("hecho");
        if (fase == SaDuJoErFase.RAM) btnComprobar.getStyleClass().add("accent");
        if (saDuJoErLeidoOk || fase == SaDuJoErFase.GUARDADO || fase == SaDuJoErFase.SIN_RESPUESTA) btnComprobar.getStyleClass().add("hecho");
        if (saDuJoErLeidoOk && chkVisto.isSelected() && !guardarIntentado) btnGuardar.getStyleClass().add("accent");
        if (fase == SaDuJoErFase.GUARDADO) btnGuardar.getStyleClass().add("hecho");
        progreso.setVisible(ocupado);
        progreso.setManaged(ocupado);
        estado.saDuJoErRamSinGuardarProperty().set(planAplicado != null && fase != SaDuJoErFase.GUARDADO);
    }

    private void saDuJoErResultado(String saDuJoErTexto, String saDuJoErTipo, String saDuJoErTitulo, String saDuJoErNota) {
        btnResultado.setText(saDuJoErTexto);
        btnResultado.getStyleClass().removeAll("ok", "aviso", "error");
        btnResultado.getStyleClass().add(saDuJoErTipo);
        btnResultado.setVisible(true);
        btnResultado.setManaged(true);
        tituloResultado = saDuJoErTitulo;
        notaResultado = saDuJoErNota;
    }

    @FXML
    void saDuJoErVerDetalles() {
        boolean saDuJoErVer = !panelDetalles.isVisible();
        lblDetallesTitulo.setText(tituloResultado);
        lblNotaDetalles.setText(notaResultado);
        lblNotaDetalles.setVisible(!notaResultado.isEmpty());
        lblNotaDetalles.setManaged(!notaResultado.isEmpty());
        boxComprobacion.getChildren().clear();
        if (lectura != null && fase == SaDuJoErFase.LEIDO) {
            for (SaDuJoErSeteoMano.SaDuJoErComprobacion saDuJoErC : lectura) {
                Label saDuJoErL = new Label(saDuJoErC.texto(), new FontIcon(saDuJoErC.ok() ? Feather.CHECK : Feather.X));
                saDuJoErL.setWrapText(true);
                saDuJoErL.getStyleClass().addAll("linea-comprobacion", saDuJoErC.ok() ? "si" : "no");
                boxComprobacion.getChildren().add(saDuJoErL);
            }
        }
        panelDetalles.setVisible(saDuJoErVer);
        panelDetalles.setManaged(saDuJoErVer);
    }

    @FXML
    void saDuJoErCerrarDetalles() {
        panelDetalles.setVisible(false);
        panelDetalles.setManaged(false);
    }

    // ================================================================== tarjeta

    @FXML
    void saDuJoErSetear() {
        SaDuJoErInfoTarjeta saDuJoErT = estado.saDuJoErTarjetaProperty().get();
        SaDuJoErMapaMano.SaDuJoErRevision saDuJoErR = mapa.saDuJoErRevisar();
        if (saDuJoErT == null || plan == null || btnSetear.isDisabled()) {
            if (!saDuJoErR.listo()) {
                notificador.saDuJoErInfo(saDuJoErR.exceso() ? "Pasa el máximo de 650.000 px por puerto."
                        : "Faltan " + saDuJoErR.faltan().size() + " gabinetes: numéralos o márcalos vacíos.");
            }
            return;
        }
        SaDuJoErPlanSeteo saDuJoErElegido = plan;
        String[] saDuJoErLineas = saDuJoErElegido.saDuJoErDescribir().split("\n");
        String saDuJoErDetalle = saDuJoErLineas.length > 18
                ? String.join("\n", Arrays.copyOf(saDuJoErLineas, 16)) + "\n   … (" + (saDuJoErLineas.length - 16) + " líneas más)"
                : String.join("\n", saDuJoErLineas);
        int saDuJoErNv = mapa.saDuJoErColumnas() * mapa.saDuJoErFilas() - saDuJoErR.activas().size();
        String saDuJoErTexto = "Se escribirá en " + saDuJoErT.nombre() + " (" + saDuJoErT.puertoSerie() + "), solo en RAM:\n" + saDuJoErElegido.saDuJoErResumen()
                + "\n\n" + saDuJoErDetalle
                + (saDuJoErNv > 0 ? "\nVacíos (sin receptora): " + saDuJoErNv : "")
                + "\n\nAntes se guarda un respaldo en " + tarjetas.saDuJoErCarpetaRespaldos() + "."
                + "\nNo se toca el brillo, ni el firmware, ni se hace reset de fábrica."
                + "\nTodavía NO se guarda en la tarjeta. Después: «Leer y comprobar»."
                + (saDuJoErElegido.probado() ? "" : "\n\nATENCIÓN: configuración NO probada en hardware real.");
        LOG.info("[Interfaz] Setear a mano: botón Setear pulsado; se muestra la confirmación");
        if (!notificador.saDuJoErConfirmar("¿Setear la tarjeta?", saDuJoErTexto)) {
            LOG.info("[Interfaz] Setear a mano: cancelado por el usuario, no se escribió nada");
            return;
        }
        LOG.info("[Interfaz] Setear a mano: confirmado por el usuario ({} receptoras, P1 {}, P2 {})",
                saDuJoErElegido.saDuJoErTotalReceptoras(), saDuJoErR.n1(), saDuJoErR.n2());
        boolean saDuJoErPermitir = chkNoProbado.isSelected();
        saDuJoErEjecutar("Seteando en RAM…", saDuJoErLog -> tarjetas.saDuJoErSetear(saDuJoErT.puertoSerie(), saDuJoErElegido, false, saDuJoErPermitir, saDuJoErLog), saDuJoErRes -> {
            if (saDuJoErRes.correcto()) {
                fase = SaDuJoErFase.RAM;
                planAplicado = saDuJoErElegido;
                respaldoAplicado = saDuJoErRes.respaldo();
                lectura = null;
                guardarIntentado = false;
                chkVisto.setSelected(false);
                btnResultado.setVisible(false);
                btnResultado.setManaged(false);
                notificador.saDuJoErExito("Aplicado en RAM. Ahora: Leer y comprobar.");
            } else {
                saDuJoErResultado("✗ No se pudo setear", "error", "No se pudo setear",
                        saDuJoErRes.mensaje() + (saDuJoErRes.revertido() ? " La app volvió al respaldo: la pantalla quedó como estaba." : ""));
            }
        });
    }

    @FXML
    void saDuJoErComprobar() {
        SaDuJoErInfoTarjeta saDuJoErT = estado.saDuJoErTarjetaProperty().get();
        if (saDuJoErT == null || planAplicado == null || btnComprobar.isDisabled()) {
            return;
        }
        LOG.info("[Interfaz] Setear a mano: Leer y comprobar (solo lectura: descubrimiento 0x01000000 = 00 y lectura)");
        SaDuJoErPlanSeteo saDuJoErAplicado = planAplicado;
        leyendo = true;
        ocupado = true;
        saDuJoErPie();
        saDuJoErMostrarRegistro("Leyendo la tarjeta (solo lectura)…");
        Consumer<String> saDuJoErLog = saDuJoErM -> Platform.runLater(() -> txtRegistro.appendText(saDuJoErM + "\n"));
        Task<SaDuJoErInfoTarjeta> saDuJoErTarea = new Task<>() {
            @Override
            protected SaDuJoErInfoTarjeta call() {
                return tarjetas.saDuJoErBuscar(saDuJoErT.puertoSerie(), saDuJoErLog);
            }
        };
        saDuJoErTarea.setOnSucceeded(saDuJoErE -> {
            leyendo = false;
            ocupado = false;
            lectura = SaDuJoErSeteoMano.saDuJoErComparar(saDuJoErAplicado, saDuJoErTarea.getValue());
            fase = SaDuJoErFase.LEIDO;
            chkVisto.setSelected(false);
            boolean saDuJoErOk = lectura.stream().allMatch(SaDuJoErSeteoMano.SaDuJoErComprobacion::ok);
            LOG.info("[Interfaz] Leer y comprobar: {}", saDuJoErOk ? "igual a lo seteado" : "NO coincide con lo seteado");
            lectura.forEach(saDuJoErC -> txtRegistro.appendText((saDuJoErC.ok() ? "✔ " : "✖ ") + saDuJoErC.texto() + "\n"));
            if (saDuJoErOk) {
                saDuJoErResultado("✓ Tarjeta ordenada, igual a lo seteado", "ok", "La tarjeta está ordenada",
                        "La tarjeta no puede ver el LED: mira tú que cada número esté derecho y en su lugar, y marca la casilla para guardar.");
            } else {
                saDuJoErResultado("✗ La tarjeta no está como la seteaste: no guardes", "error", "La tarjeta no está como la seteaste",
                        "No guardes. Corrige el mapa y vuelve a Setear, o apaga y prende la pantalla para volver a lo que ya estaba guardado.");
            }
            saDuJoErRefrescar();
        });
        saDuJoErTarea.setOnFailed(saDuJoErE -> {
            leyendo = false;
            ocupado = false;
            String saDuJoErMsg = saDuJoErTarea.getException().getMessage();
            LOG.warn("[Interfaz] Leer y comprobar falló: {}", saDuJoErMsg);
            txtRegistro.appendText("✖ " + saDuJoErMsg + "\n");
            notificador.saDuJoErError(saDuJoErMsg);
            saDuJoErRefrescar();
        });
        Thread saDuJoErHilo = new Thread(saDuJoErTarea, "comprobar-tarjeta");
        saDuJoErHilo.setDaemon(true);
        saDuJoErHilo.start();
    }

    @FXML
    void saDuJoErGuardar() {
        SaDuJoErInfoTarjeta saDuJoErT = estado.saDuJoErTarjetaProperty().get();
        if (saDuJoErT == null || planAplicado == null || btnGuardar.isDisabled()) {
            return;
        }
        LOG.info("[Interfaz] Setear a mano: botón Guardar pulsado; se muestra la confirmación");
        if (!notificador.saDuJoErConfirmar("¿Guardar en el procesador?",
                "Se guardará en la memoria de la emisora y de las receptoras, para que quede al apagar, esto"
                        + " (comprobado con «Leer y comprobar»):\n\n" + planAplicado.saDuJoErDescribir() + "\n\n"
                        + "Una sola vez. La emisora puede tardar en responder (se espera hasta 5 s). Si no confirma, NO se"
                        + " repite: apaga y prende la pantalla y pulsa Actualizar en «Conectar» para comprobarlo.")) {
            LOG.info("[Interfaz] Setear a mano: Guardar cancelado por el usuario, no se guardó nada");
            return;
        }
        LOG.info("[Interfaz] Setear a mano: Guardar confirmado por el usuario");
        guardarIntentado = true;
        SaDuJoErPlanSeteo saDuJoErP = planAplicado;
        saDuJoErEjecutar("Guardando…", saDuJoErLog -> tarjetas.saDuJoErGuardar(saDuJoErT.puertoSerie(), saDuJoErP, respaldoAplicado, saDuJoErLog), saDuJoErRes -> {
            if (saDuJoErRes.correcto() && Boolean.TRUE.equals(saDuJoErRes.guardadoEmisora()) && !saDuJoErRes.mensaje().contains("INCIERTO")) {
                fase = SaDuJoErFase.GUARDADO;
                planAplicado = null;
                saDuJoErResultado("✓ Guardado en el procesador", "ok", "Guardado", saDuJoErRes.mensaje());
                notificador.saDuJoErExito("Guardado en el procesador.");
            } else if (saDuJoErRes.correcto()) {
                fase = SaDuJoErFase.SIN_RESPUESTA;
                saDuJoErResultado("Sin respuesta al guardar: no lo repitas", "aviso", "La tarjeta no confirmó el guardado",
                        "Puede que sí se haya guardado. No lo repitas. Apaga y prende la pantalla y pulsa Actualizar en «Conectar».");
            } else {
                fase = SaDuJoErFase.FALLO_GUARDAR;
                saDuJoErResultado("✗ No se guardó", "error", "No se guardó", saDuJoErRes.mensaje());
            }
        });
    }

    @FXML
    void saDuJoErRestaurar() {
        SaDuJoErInfoTarjeta saDuJoErT = estado.saDuJoErTarjetaProperty().get();
        if (saDuJoErT == null) {
            return;
        }
        FileChooser saDuJoErFc = new FileChooser();
        saDuJoErFc.setTitle("Elegir respaldo de la tarjeta");
        saDuJoErFc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Respaldo de LED Setup", "*.properties"));
        File saDuJoErCarpeta = tarjetas.saDuJoErCarpetaRespaldos().toFile();
        if (saDuJoErCarpeta.isDirectory()) {
            saDuJoErFc.setInitialDirectory(saDuJoErCarpeta);
        }
        LOG.info("[Interfaz] Setear a mano: botón Restaurar respaldo pulsado");
        File saDuJoErArchivo = saDuJoErFc.showOpenDialog(raiz.getScene().getWindow());
        if (saDuJoErArchivo == null || !notificador.saDuJoErConfirmar("¿Restaurar respaldo?",
                "Se volverán a escribir las áreas de puerto, posiciones y cargas de " + saDuJoErArchivo.getName()
                        + ". Antes se hace un respaldo del estado actual. Solo RAM: no se guarda en la tarjeta hasta que pulses Guardar.")) {
            LOG.info("[Interfaz] Restaurar cancelado por el usuario: no se escribió nada");
            return;
        }
        LOG.info("[Interfaz] Restaurar confirmado por el usuario: {}", saDuJoErArchivo.getName());
        saDuJoErEjecutar("Restaurando…", saDuJoErLog -> tarjetas.saDuJoErRestaurar(saDuJoErT.puertoSerie(), saDuJoErArchivo.toPath(), false, saDuJoErLog), saDuJoErRes -> {
            if (saDuJoErRes.correcto()) {
                fase = SaDuJoErFase.RAM;
                planAplicado = SaDuJoErTarjetaNovastarService.saDuJoErPlanDesde(SaDuJoErRespaldoTarjeta.saDuJoErLeer(saDuJoErArchivo.toPath()));
                respaldoAplicado = saDuJoErRes.respaldo();
                lectura = null;
                guardarIntentado = false;
                chkVisto.setSelected(false);
                btnResultado.setVisible(false);
                btnResultado.setManaged(false);
                notificador.saDuJoErInfo("Respaldo restaurado en RAM. Si quieres dejarlo fijo: Leer y comprobar, y después Guardar.");
            } else {
                saDuJoErResultado("✗ No se pudo restaurar", "error", "No se pudo restaurar", saDuJoErRes.mensaje());
            }
        });
    }

    @FXML
    void saDuJoErAbrirRegistro() {
        saDuJoErAbrirCarpeta(Path.of(archivoRegistro).toAbsolutePath().getParent());
    }

    @FXML
    void saDuJoErAbrirRespaldos() {
        saDuJoErAbrirCarpeta(tarjetas.saDuJoErCarpetaRespaldos());
    }

    private void saDuJoErAbrirCarpeta(Path saDuJoErCarpeta) {
        try {
            Files.createDirectories(saDuJoErCarpeta);
            abridor.saDuJoErAbrir(saDuJoErCarpeta.toFile());
        } catch (Exception saDuJoErE) {
            notificador.saDuJoErError("No se pudo abrir " + saDuJoErCarpeta + ": " + saDuJoErE.getMessage());
        }
    }

    private void saDuJoErMostrarRegistro(String saDuJoErTitulo) {
        txtRegistro.setText(saDuJoErTitulo + "\n");
    }

    private void saDuJoErEjecutar(String saDuJoErTitulo, Function<Consumer<String>, SaDuJoErResultadoSeteo> saDuJoErTrabajo, Consumer<SaDuJoErResultadoSeteo> saDuJoErAlTerminar) {
        ocupado = true;
        saDuJoErRefrescar();
        saDuJoErMostrarRegistro(saDuJoErTitulo);
        Consumer<String> saDuJoErLog = saDuJoErM -> Platform.runLater(() -> txtRegistro.appendText(saDuJoErM + "\n"));
        Task<SaDuJoErResultadoSeteo> saDuJoErTarea = new Task<>() {
            @Override
            protected SaDuJoErResultadoSeteo call() {
                return saDuJoErTrabajo.apply(saDuJoErLog);
            }
        };
        saDuJoErTarea.setOnSucceeded(saDuJoErE -> {
            SaDuJoErResultadoSeteo saDuJoErR = saDuJoErTarea.getValue();
            ocupado = false;
            LOG.info("[Interfaz] {} terminó: {} - {}", saDuJoErTitulo, saDuJoErR.correcto() ? "CORRECTO" : "NO CORRECTO", saDuJoErR.mensaje());
            txtRegistro.appendText((saDuJoErR.correcto() ? "✔ " : "✖ ") + saDuJoErR.mensaje() + "\n");
            if (saDuJoErR.respaldo() != null) {
                txtRegistro.appendText("Respaldo: " + saDuJoErR.respaldo().toAbsolutePath() + "\n");
            }
            if (!saDuJoErR.correcto()) {
                notificador.saDuJoErError(saDuJoErR.mensaje());
            }
            saDuJoErAlTerminar.accept(saDuJoErR);
            saDuJoErRefrescar();
        });
        saDuJoErTarea.setOnFailed(saDuJoErE -> {
            ocupado = false;
            String saDuJoErMsg = saDuJoErTarea.getException().getMessage();
            LOG.warn("[Interfaz] {} falló: {}", saDuJoErTitulo, saDuJoErMsg);
            txtRegistro.appendText("✖ " + saDuJoErMsg + "\n");
            notificador.saDuJoErError(saDuJoErMsg);
            saDuJoErResultado("✗ " + saDuJoErTitulo.replace("…", "") + " falló", "error", "Algo falló", saDuJoErMsg);
            saDuJoErRefrescar();
        });
        Thread saDuJoErHilo = new Thread(saDuJoErTarea, "tarjeta-novastar");
        saDuJoErHilo.setDaemon(true);
        saDuJoErHilo.start();
    }

    private static String saDuJoErNum(int saDuJoErN) {
        return String.format("#%03d", saDuJoErN);
    }

    private static String saDuJoErMiles(long saDuJoErN) {
        return String.format("%,d", saDuJoErN).replace(',', '.');
    }

    /** Para las pruebas de interfaz. */
    SaDuJoErMapaMano saDuJoErMapa() {
        return mapa;
    }

    SaDuJoErFase saDuJoErFase() {
        return fase;
    }
}
