package com.ejemplo.pantallasled.controller;

import com.ejemplo.pantallasled.exception.SaDuJoErNegocioException;
import com.ejemplo.pantallasled.model.*;
import com.ejemplo.pantallasled.service.SaDuJoErCalculadoraPantalla;
import com.ejemplo.pantallasled.service.SaDuJoErCatalogoService;
import com.ejemplo.pantallasled.service.SaDuJoErExportadorService;
import com.ejemplo.pantallasled.service.SaDuJoErProyectoService;
import com.ejemplo.pantallasled.ui.*;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.embed.swing.SwingFXUtils;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.*;
import javafx.scene.shape.Rectangle;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.stage.FileChooser;
import javafx.util.StringConverter;
import lombok.RequiredArgsConstructor;
import org.kordamp.ikonli.feather.Feather;
import org.kordamp.ikonli.javafx.FontIcon;
import org.springframework.stereotype.Component;

import javax.imageio.ImageIO;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.function.Function;

/**
 * Pantalla principal: el formulario de la izquierda y todos los resultados a la derecha.
 * Cada cambio recalcula al instante (los calculos son locales y tardan menos de 1 ms).
 */
@Component
@RequiredArgsConstructor
public class SaDuJoErDisenadorController {

    private final SaDuJoErCatalogoService catalogo;
    private final SaDuJoErProyectoService proyectos;
    private final SaDuJoErCalculadoraPantalla calculadora;
    private final SaDuJoErExportadorService exportador;
    private final SaDuJoErEstadoSesion estado;
    private final SaDuJoErNotificador notificador;
    private final SaDuJoErAbridorArchivos abridor;

    @FXML private Label lblEstado;
    @FXML private TextField txtNombre;
    @FXML private TextField txtCliente;
    @FXML private ComboBox<SaDuJoErModulo> cbModulo;
    @FXML private Label lblFicha;
    @FXML private Spinner<Double> spAncho;
    @FXML private Spinner<Double> spAlto;
    @FXML private Spinner<Integer> spModX;
    @FXML private Spinner<Integer> spModY;
    @FXML private Label lblGabinete;
    @FXML private ComboBox<SaDuJoErTarjetaEmisora> cbEmisora;
    @FXML private ComboBox<SaDuJoErTarjetaReceptora> cbReceptora;
    @FXML private ComboBox<SaDuJoErSentidoCableado> cbSentido;
    @FXML private ComboBox<SaDuJoErEsquina> cbEsquina;
    @FXML private ComboBox<Integer> cbVoltaje;
    @FXML private TextArea txtNotas;
    @FXML private GridPane gridKpis;
    @FXML private ToggleButton tgAtras;
    @FXML private SaDuJoErMapaCableado mapa;
    @FXML private FlowPane leyenda;
    @FXML private Label lblInfoGabinete;
    @FXML private VBox boxAlertas;
    @FXML private VBox boxPasos;
    @FXML private TableView<SaDuJoErGabinete> tablaReceptoras;
    @FXML private GridPane gridMateriales;
    @FXML private SaDuJoErEditorPiezas editorPiezas;
    @FXML private Label lblModoPiezas;
    @FXML private VBox boxRectangular;
    @FXML private TabPane tabsResultado;
    @FXML private Label lblResumen;
    @FXML private ToggleButton tgVerMapa;
    @FXML private ToggleButton tgVerEditor;
    @FXML private HBox vistaMapa;
    @FXML private Button btnAnterior;
    @FXML private Button btnSiguiente;
    @FXML private Label lblPaso;

    private static final int PASOS = 4;
    private static final String[] AYUDA_PASOS = {
            "Paso 1 de 4: conecta el procesador y revisa los datos de tu pantalla a la izquierda.",
            "Paso 2 de 4: revisa el mapa de cableado. Si tiene lingotes o figuras, dibuja la forma.",
            "Paso 3 de 4: revisa lo que se escribirá y setea la tarjeta (o hazlo a mano con NovaLCT).",
            "Paso 4 de 4: muestra el patrón en la LED y revisa que todo se vea bien."};

    private SaDuJoErProyecto actual;
    private SaDuJoErResultadoPantalla resultado;
    private boolean cargando;
    private boolean sinGuardar;

    @FXML
    public void initialize() {
        SaDuJoErSpinners.saDuJoErDecimal(spAncho, 0.1, 200, 3, 0.1);
        SaDuJoErSpinners.saDuJoErDecimal(spAlto, 0.1, 100, 2, 0.1);
        SaDuJoErSpinners.saDuJoErEntero(spModX, 1, 20, 2);
        SaDuJoErSpinners.saDuJoErEntero(spModY, 1, 20, 2);
        cbSentido.getItems().setAll(SaDuJoErSentidoCableado.values());
        cbEsquina.getItems().setAll(SaDuJoErEsquina.values());
        cbVoltaje.getItems().setAll(220, 110, 380);
        cbVoltaje.setConverter(new StringConverter<>() {
            @Override
            public String toString(Integer saDuJoErV) {
                return saDuJoErV == null ? "" : saDuJoErV + " V";
            }

            @Override
            public Integer fromString(String saDuJoErS) {
                return Integer.parseInt(saDuJoErS.replace("V", "").trim());
            }
        });
        saDuJoErConfigurarTabla();
        saDuJoErCargarCatalogo();

        // Cualquier cambio en el formulario recalcula todo
        for (var saDuJoErCampo : List.of(txtNombre.textProperty(), txtCliente.textProperty(), txtNotas.textProperty(),
                spAncho.getEditor().textProperty(), spAlto.getEditor().textProperty(),
                spModX.getEditor().textProperty(), spModY.getEditor().textProperty())) {
            saDuJoErCampo.addListener((saDuJoErO, saDuJoErA, saDuJoErB) -> saDuJoErAlCambiar());
        }
        for (var saDuJoErCombo : List.of(cbModulo, cbEmisora, cbReceptora, cbSentido, cbEsquina, cbVoltaje)) {
            saDuJoErCombo.valueProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErB) -> saDuJoErAlCambiar());
        }
        for (var saDuJoErSp : List.of(spAncho, spAlto)) {
            saDuJoErSp.valueProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErB) -> saDuJoErAlCambiar());
        }
        for (var saDuJoErSp : List.of(spModX, spModY)) {
            saDuJoErSp.valueProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErB) -> saDuJoErAlCambiar());
        }
        tgAtras.selectedProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErB) -> saDuJoErDibujarMapa());
        saDuJoErConfigurarPasos();
        editorPiezas.saDuJoErSetAlCambiar(this::saDuJoErAlCambiar);
        // las plantillas parten de la pantalla rectangular que se ve ahora
        editorPiezas.saDuJoErSetPiezaBase(() -> SaDuJoErPieza.builder().nombre("Main")
                .ancho(resultado == null ? 4 : resultado.columnas())
                .alto(resultado == null ? 3 : resultado.filas())
                .entrada(cbEsquina.getValue()).sentido(cbSentido.getValue()).build());
        mapa.saDuJoErSetAlPasarEncima(this::saDuJoErMostrarGabinete);

        estado.saDuJoErAbrirProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErP) -> {
            if (saDuJoErP != null) {
                saDuJoErCargar(saDuJoErP);
            }
        });
        estado.saDuJoErVersionCatalogoProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErB) -> {
            saDuJoErCargarCatalogo();
            saDuJoErRecalcular();
        });

        List<SaDuJoErProyecto> saDuJoErGuardados = proyectos.saDuJoErListar(null);
        saDuJoErCargar(saDuJoErGuardados.isEmpty() ? proyectos.saDuJoErNuevo() : saDuJoErGuardados.get(0));
    }

    // ------------------------------------------------------------ formulario

    private void saDuJoErCargarCatalogo() {
        boolean saDuJoErAntes = cargando;
        cargando = true;
        SaDuJoErModulo saDuJoErM = cbModulo.getValue();
        SaDuJoErTarjetaEmisora saDuJoErE = cbEmisora.getValue();
        SaDuJoErTarjetaReceptora saDuJoErR = cbReceptora.getValue();
        cbModulo.getItems().setAll(catalogo.saDuJoErListarModulos());
        cbEmisora.getItems().setAll(catalogo.saDuJoErListarEmisoras());
        cbReceptora.getItems().setAll(catalogo.saDuJoErListarReceptoras());
        saDuJoErSeleccionar(cbModulo, saDuJoErM);
        saDuJoErSeleccionar(cbEmisora, saDuJoErE);
        saDuJoErSeleccionar(cbReceptora, saDuJoErR);
        cargando = saDuJoErAntes;
        if (!cargando && actual != null) {
            actual = saDuJoErLeerFormulario();
        }
    }

    private static <T> void saDuJoErSeleccionar(ComboBox<T> saDuJoErCombo, T saDuJoErValor) {
        if (saDuJoErValor == null) {
            return;
        }
        // Se busca el elemento recargado de la base de datos (mismo id, datos nuevos)
        saDuJoErCombo.getItems().stream().filter(saDuJoErValor::equals).findFirst()
                .ifPresentOrElse(saDuJoErCombo::setValue, () -> saDuJoErCombo.setValue(saDuJoErCombo.getItems().isEmpty() ? null : saDuJoErCombo.getItems().get(0)));
    }

    private void saDuJoErCargar(SaDuJoErProyecto saDuJoErP) {
        cargando = true;
        actual = saDuJoErP;
        txtNombre.setText(saDuJoErP.getNombre());
        txtCliente.setText(saDuJoErP.getCliente() == null ? "" : saDuJoErP.getCliente());
        saDuJoErSeleccionar(cbModulo, saDuJoErP.getModulo());
        saDuJoErSeleccionar(cbEmisora, saDuJoErP.getEmisora());
        saDuJoErSeleccionar(cbReceptora, saDuJoErP.getReceptora());
        spAncho.getValueFactory().setValue(saDuJoErP.getAnchoDeseadoM());
        spAlto.getValueFactory().setValue(saDuJoErP.getAltoDeseadoM());
        spModX.getValueFactory().setValue(saDuJoErP.getModulosAncho());
        spModY.getValueFactory().setValue(saDuJoErP.getModulosAlto());
        cbSentido.setValue(saDuJoErP.getSentido());
        cbEsquina.setValue(saDuJoErP.getEsquina());
        cbVoltaje.setValue(saDuJoErP.getVoltaje());
        txtNotas.setText(saDuJoErP.getNotas() == null ? "" : saDuJoErP.getNotas());
        editorPiezas.saDuJoErSetPiezas(SaDuJoErProyectoService.saDuJoErCopiarPiezas(saDuJoErP.getPiezas()));
        cargando = false;
        sinGuardar = false;
        actual = saDuJoErLeerFormulario();
        saDuJoErRecalcular();
    }

    private SaDuJoErProyecto saDuJoErLeerFormulario() {
        return actual.toBuilder()
                .nombre(txtNombre.getText())
                .cliente(txtCliente.getText())
                .modulo(cbModulo.getValue())
                .emisora(cbEmisora.getValue())
                .receptora(cbReceptora.getValue())
                .anchoDeseadoM(SaDuJoErSpinners.saDuJoErLeerDecimal(spAncho))
                .altoDeseadoM(SaDuJoErSpinners.saDuJoErLeerDecimal(spAlto))
                .modulosAncho(SaDuJoErSpinners.saDuJoErLeerEntero(spModX))
                .modulosAlto(SaDuJoErSpinners.saDuJoErLeerEntero(spModY))
                .sentido(cbSentido.getValue())
                .esquina(cbEsquina.getValue())
                .voltaje(cbVoltaje.getValue() == null ? 220 : cbVoltaje.getValue())
                .notas(txtNotas.getText())
                .piezas(SaDuJoErProyectoService.saDuJoErCopiarPiezas(editorPiezas.saDuJoErGetPiezas()))
                .build();
    }

    private void saDuJoErAlCambiar() {
        if (cargando || actual == null) {
            return;
        }
        actual = saDuJoErLeerFormulario();
        sinGuardar = true;
        saDuJoErRecalcular();
    }

    // ------------------------------------------------------------ resultados

    private void saDuJoErRecalcular() {
        if (actual == null || actual.getModulo() == null || actual.getEmisora() == null
                || actual.getReceptora() == null || actual.getSentido() == null || actual.getEsquina() == null) {
            return;
        }
        resultado = calculadora.saDuJoErCalcular(actual);
        estado.saDuJoErProyectoActualProperty().set(actual);
        estado.saDuJoErResultadoActualProperty().set(resultado);
        SaDuJoErModulo saDuJoErM = actual.getModulo();
        lblFicha.setText(saDuJoErM.getAnchoMm() + " x " + saDuJoErM.getAltoMm() + " mm  |  " + saDuJoErM.getPixelesX() + " x " + saDuJoErM.getPixelesY()
                + " px\nEscaneo " + saDuJoErM.getEscaneo() + "  |  Chip " + saDuJoErM.getChip() + "  |  " + saDuJoErM.getAmbiente());
        lblGabinete.setText("Gabinete: " + resultado.gabineteMmX() + " x " + resultado.gabineteMmY() + " mm  |  "
                + resultado.gabinetePxX() + " x " + resultado.gabinetePxY() + " px");
        boolean saDuJoErPorPiezas = actual.saDuJoErPorPiezas();
        boxRectangular.setVisible(!saDuJoErPorPiezas);
        boxRectangular.setManaged(!saDuJoErPorPiezas);
        lblModoPiezas.setVisible(saDuJoErPorPiezas);
        lblModoPiezas.setManaged(saDuJoErPorPiezas);
        editorPiezas.saDuJoErMostrar(resultado);
        saDuJoErActualizarEstado();
        saDuJoErMostrarResumen();
        saDuJoErMostrarKpis();
        saDuJoErDibujarMapa();
        saDuJoErMostrarAlertas();
        saDuJoErMostrarPasos();
        tablaReceptoras.getItems().setAll(resultado.recorrido());
        saDuJoErMostrarMateriales();
    }

    private void saDuJoErActualizarEstado() {
        lblEstado.getStyleClass().removeAll("guardado", "sin-guardar");
        if (actual.getId() == null) {
            lblEstado.setText("Nuevo, sin guardar");
            lblEstado.getStyleClass().add("sin-guardar");
        } else if (sinGuardar) {
            lblEstado.setText("Cambios sin guardar");
            lblEstado.getStyleClass().add("sin-guardar");
        } else {
            lblEstado.setText("Guardado");
            lblEstado.getStyleClass().add("guardado");
        }
    }

    private void saDuJoErMostrarKpis() {
        SaDuJoErResultadoPantalla saDuJoErR = resultado;
        gridKpis.getChildren().clear();
        gridKpis.getColumnConstraints().clear();
        long saDuJoErErrores = saDuJoErR.alertas().stream().filter(saDuJoErA -> saDuJoErA.nivel() == SaDuJoErNivelAlerta.ERROR).count();
        Object[][] saDuJoErDatos = {
                {saDuJoErR.resolucionX() + " x " + saDuJoErR.resolucionY(), "Resolución (px)", Feather.MONITOR, false},
                {SaDuJoErFormatos.saDuJoErDos(saDuJoErR.anchoRealM()) + " x " + SaDuJoErFormatos.saDuJoErDos(saDuJoErR.altoRealM()) + " m", "Medida real", Feather.MAXIMIZE, false},
                {String.valueOf(saDuJoErR.gabinetes()), "Gabinetes (" + saDuJoErR.gabinetePxX() + " x " + saDuJoErR.gabinetePxY() + " px)", Feather.GRID, false},
                {saDuJoErR.puertosUsados() + " de " + saDuJoErR.puertosDisponibles(), "Puertos de red", Feather.SHARE_2,
                        saDuJoErR.puertosUsados() > saDuJoErR.puertosDisponibles()},
                {saDuJoErErrores == 0 ? "Todo bien" : saDuJoErErrores + (saDuJoErErrores == 1 ? " error" : " errores"),
                        saDuJoErErrores == 0 ? "Revisión" : "Mira la revisión (paso 2)",
                        saDuJoErErrores == 0 ? Feather.CHECK_CIRCLE : Feather.ALERT_OCTAGON, saDuJoErErrores > 0},
        };
        for (int saDuJoErI = 0; saDuJoErI < saDuJoErDatos.length; saDuJoErI++) {
            ColumnConstraints saDuJoErCc = new ColumnConstraints();
            saDuJoErCc.setPercentWidth(100.0 / saDuJoErDatos.length);
            gridKpis.getColumnConstraints().add(saDuJoErCc);
            Label saDuJoErValor = new Label((String) saDuJoErDatos[saDuJoErI][0]);
            saDuJoErValor.getStyleClass().add("kpi-valor");
            Label saDuJoErEtiqueta = new Label((String) saDuJoErDatos[saDuJoErI][1], new FontIcon((Feather) saDuJoErDatos[saDuJoErI][2]));
            saDuJoErEtiqueta.getStyleClass().add("kpi-etiqueta");
            VBox saDuJoErTile = new VBox(2, saDuJoErValor, saDuJoErEtiqueta);
            saDuJoErTile.getStyleClass().add("kpi");
            if ((boolean) saDuJoErDatos[saDuJoErI][3]) {
                saDuJoErTile.getStyleClass().add("kpi-error");
            }
            gridKpis.add(saDuJoErTile, saDuJoErI, 0);
        }
    }

    // ------------------------------------------------------------ asistente de pasos

    private void saDuJoErConfigurarPasos() {
        ToggleGroup saDuJoErVista = new ToggleGroup();
        tgVerMapa.setToggleGroup(saDuJoErVista);
        tgVerEditor.setToggleGroup(saDuJoErVista);
        // que siempre quede una vista elegida
        saDuJoErVista.selectedToggleProperty().addListener((saDuJoErO, saDuJoErAntes, saDuJoErAhora) -> {
            if (saDuJoErAhora == null) {
                saDuJoErVista.selectToggle(saDuJoErAntes);
            }
        });
        vistaMapa.visibleProperty().bind(tgVerMapa.selectedProperty());
        editorPiezas.visibleProperty().bind(tgVerEditor.selectedProperty());
        tgAtras.visibleProperty().bind(tgVerMapa.selectedProperty());
        tabsResultado.getSelectionModel().selectedIndexProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErB) -> saDuJoErActualizarBarraPasos());
        saDuJoErActualizarBarraPasos();
    }

    private void saDuJoErActualizarBarraPasos() {
        int saDuJoErI = tabsResultado.getSelectionModel().getSelectedIndex();
        boolean saDuJoErEsPaso = saDuJoErI >= 0 && saDuJoErI < PASOS;
        btnAnterior.setDisable(saDuJoErI <= 0);
        btnSiguiente.setDisable(saDuJoErI >= PASOS - 1);
        btnSiguiente.setVisible(saDuJoErEsPaso);
        btnAnterior.setVisible(saDuJoErEsPaso);
        lblPaso.setText(saDuJoErEsPaso ? AYUDA_PASOS[saDuJoErI] : "Datos extra. Vuelve a los pasos con las pestañas de arriba.");
    }

    @FXML
    private void saDuJoErPasoAnterior() {
        tabsResultado.getSelectionModel().selectPrevious();
    }

    @FXML
    private void saDuJoErPasoSiguiente() {
        int saDuJoErI = tabsResultado.getSelectionModel().getSelectedIndex();
        if (saDuJoErI < PASOS - 1) {
            tabsResultado.getSelectionModel().select(saDuJoErI + 1);
        }
    }

    private void saDuJoErMostrarResumen() {
        SaDuJoErResultadoPantalla saDuJoErR = resultado;
        StringBuilder saDuJoErSb = new StringBuilder();
        saDuJoErSb.append(actual.getModulo().getNombre()).append(", gabinete de ").append(saDuJoErR.gabinetePxX()).append(" x ")
                .append(saDuJoErR.gabinetePxY()).append(" px (").append(actual.getModulosAncho()).append(" x ")
                .append(actual.getModulosAlto()).append(" módulos).\n");
        if (actual.saDuJoErPorPiezas()) {
            saDuJoErSb.append(actual.getPiezas().size()).append(" piezas: ");
            for (int saDuJoErI = 0; saDuJoErI < actual.getPiezas().size(); saDuJoErI++) {
                SaDuJoErPieza saDuJoErZ = actual.getPiezas().get(saDuJoErI);
                saDuJoErSb.append(saDuJoErI == 0 ? "" : " → ").append(saDuJoErZ.getNombre()).append(" ").append(saDuJoErZ.getAncho()).append("x").append(saDuJoErZ.getAlto());
            }
            saDuJoErSb.append(".\n");
        } else {
            saDuJoErSb.append(saDuJoErR.columnas()).append(" columnas x ").append(saDuJoErR.filas()).append(" filas de gabinetes.\n");
        }
        saDuJoErSb.append(saDuJoErR.gabinetes()).append(" receptoras ").append(actual.getReceptora().getNombre()).append(" en ")
                .append(saDuJoErR.puertosUsados()).append(saDuJoErR.puertosUsados() == 1 ? " puerto" : " puertos").append(" de la ")
                .append(actual.getEmisora().getNombre()).append(": ");
        int[] saDuJoErPorPuerto = saDuJoErR.saDuJoErGabinetesPorPuerto();
        for (int saDuJoErI = 0; saDuJoErI < saDuJoErPorPuerto.length; saDuJoErI++) {
            saDuJoErSb.append(saDuJoErI == 0 ? "" : ", ").append("puerto ").append(saDuJoErI + 1).append(" = ").append(saDuJoErPorPuerto[saDuJoErI]);
        }
        saDuJoErSb.append(".\nAl buscar la tarjeta (arriba), la app compara estos números con lo que realmente está conectado.");
        lblResumen.setText(saDuJoErSb.toString());
    }

    private void saDuJoErDibujarMapa() {
        if (resultado == null) {
            return;
        }
        mapa.saDuJoErMostrar(resultado, actual.getModulosAncho(), actual.getModulosAlto(), tgAtras.isSelected(), actual.getPiezas());
        leyenda.getChildren().clear();
        int[] saDuJoErPorPuerto = resultado.saDuJoErGabinetesPorPuerto();
        for (int saDuJoErI = 0; saDuJoErI < saDuJoErPorPuerto.length; saDuJoErI++) {
            Rectangle saDuJoErCuadro = new Rectangle(11, 11, SaDuJoErColoresPuerto.saDuJoErColor(saDuJoErI + 1));
            saDuJoErCuadro.setArcWidth(4);
            saDuJoErCuadro.setArcHeight(4);
            Label saDuJoErL = new Label("Puerto " + (saDuJoErI + 1) + ": " + saDuJoErPorPuerto[saDuJoErI] + " gab.", saDuJoErCuadro);
            saDuJoErL.getStyleClass().add("texto-suave");
            leyenda.getChildren().add(saDuJoErL);
        }
        Label saDuJoErInicio = new Label("Círculo blanco = donde entra el cable");
        saDuJoErInicio.getStyleClass().add("texto-suave");
        leyenda.getChildren().add(saDuJoErInicio);
        saDuJoErMostrarGabinete(null);
    }

    private void saDuJoErMostrarGabinete(SaDuJoErGabinete saDuJoErG) {
        if (saDuJoErG == null) {
            lblInfoGabinete.setText("Pasa el ratón sobre un gabinete para ver su posición.");
            return;
        }
        lblInfoGabinete.setText("Puerto " + saDuJoErG.puerto() + ", gabinete " + saDuJoErG.orden() + " del cable  |  "
                + saDuJoErG.saDuJoErUbicacion() + "  |  NovaLCT: X = " + saDuJoErG.x() + ", Y = " + saDuJoErG.y()
                + ", tamaño " + saDuJoErG.anchoPx() + " x " + saDuJoErG.altoPx());
    }

    private void saDuJoErMostrarAlertas() {
        boxAlertas.getChildren().clear();
        // primero errores, luego avisos y al final lo que esta bien
        resultado.alertas().stream()
                .sorted((saDuJoErA, saDuJoErB) -> saDuJoErB.nivel().compareTo(saDuJoErA.nivel()))
                .forEach(saDuJoErA -> {
                    Feather saDuJoErIcono = switch (saDuJoErA.nivel()) {
                        case OK -> Feather.CHECK_CIRCLE;
                        case AVISO -> Feather.ALERT_TRIANGLE;
                        case ERROR -> Feather.X_OCTAGON;
                    };
                    Label saDuJoErL = new Label(saDuJoErA.mensaje(), new FontIcon(saDuJoErIcono));
                    saDuJoErL.setWrapText(true);
                    saDuJoErL.setMaxWidth(Double.MAX_VALUE);
                    saDuJoErL.getStyleClass().addAll("alerta", "alerta-" + saDuJoErA.nivel().name().toLowerCase());
                    boxAlertas.getChildren().add(saDuJoErL);
                });
    }

    private void saDuJoErMostrarPasos() {
        boxPasos.getChildren().clear();
        int saDuJoErN = 1;
        for (SaDuJoErPasoNovaLct saDuJoErPaso : resultado.pasos()) {
            Label saDuJoErNumero = new Label(String.valueOf(saDuJoErN++));
            saDuJoErNumero.getStyleClass().add("paso-número");
            Label saDuJoErTitulo = new Label(saDuJoErPaso.titulo());
            saDuJoErTitulo.getStyleClass().add("paso-titulo");
            Label saDuJoErDetalle = new Label(saDuJoErPaso.detalle());
            saDuJoErDetalle.setWrapText(true);
            saDuJoErDetalle.getStyleClass().add("texto-suave");
            FlowPane saDuJoErValores = new FlowPane(8, 6);
            for (String saDuJoErV : saDuJoErPaso.valores()) {
                Button saDuJoErChip = new Button(saDuJoErV, new FontIcon(Feather.COPY));
                saDuJoErChip.getStyleClass().add("chip-valor");
                saDuJoErChip.setContentDisplay(ContentDisplay.RIGHT);
                saDuJoErChip.setTooltip(new Tooltip("Copiar el valor"));
                saDuJoErChip.setOnAction(saDuJoErE -> saDuJoErCopiar(saDuJoErV));
                saDuJoErValores.getChildren().add(saDuJoErChip);
            }
            VBox saDuJoErCuerpo = new VBox(4, saDuJoErTitulo, saDuJoErDetalle);
            if (!saDuJoErValores.getChildren().isEmpty()) {
                saDuJoErCuerpo.getChildren().add(saDuJoErValores);
            }
            HBox.setHgrow(saDuJoErCuerpo, Priority.ALWAYS);
            HBox saDuJoErFila = new HBox(12, saDuJoErNumero, saDuJoErCuerpo);
            saDuJoErFila.setAlignment(Pos.TOP_LEFT);
            saDuJoErFila.getStyleClass().add("tarjeta");
            boxPasos.getChildren().add(saDuJoErFila);
        }
        Label saDuJoErNota = new Label("Los nombres de los menús son los de NovaLCT 5.x en espanol; en otras versiones pueden "
                + "cambiar un poco. Los valores de las tarjetas son de referencia: revisa la ficha de tu modelo.");
        saDuJoErNota.setWrapText(true);
        saDuJoErNota.getStyleClass().add("texto-suave");
        boxPasos.getChildren().add(saDuJoErNota);
    }

    private void saDuJoErCopiar(String saDuJoErValor) {
        String saDuJoErSoloValor = saDuJoErValor.contains("=") ? saDuJoErValor.substring(saDuJoErValor.indexOf('=') + 1).trim() : saDuJoErValor;
        ClipboardContent saDuJoErC = new ClipboardContent();
        saDuJoErC.putString(saDuJoErSoloValor);
        Clipboard.getSystemClipboard().setContent(saDuJoErC);
        notificador.saDuJoErInfo("Copiado: " + saDuJoErSoloValor);
    }

    private void saDuJoErMostrarMateriales() {
        SaDuJoErResultadoPantalla saDuJoErR = resultado;
        SaDuJoErModulo saDuJoErM = actual.getModulo();
        gridMateriales.getChildren().clear();
        gridMateriales.getColumnConstraints().clear();
        for (int saDuJoErI = 0; saDuJoErI < 3; saDuJoErI++) {
            ColumnConstraints saDuJoErCc = new ColumnConstraints();
            saDuJoErCc.setPercentWidth(100 / 3.0);
            gridMateriales.getColumnConstraints().add(saDuJoErCc);
        }
        double saDuJoErDensidad = 1_000_000 / (saDuJoErM.getPitch() * saDuJoErM.getPitch());
        Object[][] saDuJoErItems = {
                {Feather.MAXIMIZE_2, SaDuJoErFormatos.saDuJoErDos(saDuJoErR.areaM2()) + " m²", "Área de la pantalla"},
                {Feather.MONITOR, SaDuJoErFormatos.saDuJoErEntero(saDuJoErR.totalPixeles()), "Píxeles en total (" + SaDuJoErFormatos.saDuJoErEntero(saDuJoErDensidad) + " px/m²)"},
                {Feather.GRID, saDuJoErR.modulos() + " módulos", saDuJoErM.getNombre() + " (" + actual.getModulosAncho() + " x "
                        + actual.getModulosAlto() + " por gabinete)"},
                {Feather.CPU, saDuJoErR.gabinetes() + " receptoras", actual.getReceptora().getNombre() + ", una por gabinete"},
                {Feather.SHARE_2, saDuJoErR.gabinetes() + " cables de red", saDuJoErR.puertosUsados() + " largos desde la emisora + "
                        + (saDuJoErR.gabinetes() - saDuJoErR.puertosUsados()) + " cortos entre gabinetes"},
                {Feather.BATTERY_CHARGING, saDuJoErR.fuentesTotales() + " fuentes 5 V", saDuJoErR.fuentesPorGabinete()
                        + " por gabinete (5 V 40 A, cargadas al 80 %)"},
                {Feather.ZAP, SaDuJoErFormatos.saDuJoErPotencia(saDuJoErR.consumoMaxW()), "Consumo máximo (todo blanco al 100 %)"},
                {Feather.ZAP_OFF, SaDuJoErFormatos.saDuJoErPotencia(saDuJoErR.consumoPromW()), "Consumo promedio con video"},
                {Feather.ACTIVITY, SaDuJoErFormatos.saDuJoErUno(saDuJoErR.corrienteMaxA()) + " A", "Corriente máxima a " + actual.getVoltaje() + " V"},
                {Feather.TOGGLE_RIGHT, saDuJoErR.circuitos16A() + " circuitos", "Llaves térmicas de 16 A recomendadas"},
                {Feather.CLOCK, SaDuJoErFormatos.saDuJoErUno(saDuJoErR.consumoPromW() * 8 / 1000) + " kWh", "Energía en 8 horas de uso"},
                {Feather.PACKAGE, SaDuJoErFormatos.saDuJoErUno(saDuJoErR.pesoKg()) + " kg", "Peso de los módulos (sin estructura)"},
                {Feather.EYE, SaDuJoErFormatos.saDuJoErUno(saDuJoErR.distanciaMinM()) + " m", "Distancia mínima de visión (ideal desde "
                        + SaDuJoErFormatos.saDuJoErUno(saDuJoErR.distanciaOptimaM()) + " m)"},
                {Feather.SUN, SaDuJoErFormatos.saDuJoErEntero(saDuJoErM.getBrilloNits()) + " nits", "Brillo del módulo (" + saDuJoErM.getAmbiente() + ")"},
        };
        for (int saDuJoErI = 0; saDuJoErI < saDuJoErItems.length; saDuJoErI++) {
            FontIcon saDuJoErIcono = new FontIcon((Feather) saDuJoErItems[saDuJoErI][0]);
            saDuJoErIcono.getStyleClass().add("icono-material");
            Label saDuJoErValor = new Label((String) saDuJoErItems[saDuJoErI][1]);
            saDuJoErValor.getStyleClass().add("kpi-valor");
            Label saDuJoErTexto = new Label((String) saDuJoErItems[saDuJoErI][2]);
            saDuJoErTexto.setWrapText(true);
            saDuJoErTexto.getStyleClass().add("texto-suave");
            VBox saDuJoErInfo = new VBox(2, saDuJoErValor, saDuJoErTexto);
            HBox saDuJoErTarjeta = new HBox(12, saDuJoErIcono, saDuJoErInfo);
            saDuJoErTarjeta.getStyleClass().add("tarjeta");
            saDuJoErTarjeta.setAlignment(Pos.CENTER_LEFT);
            saDuJoErTarjeta.setMaxWidth(Double.MAX_VALUE);
            GridPane.setFillWidth(saDuJoErTarjeta, true);
            gridMateriales.add(saDuJoErTarjeta, saDuJoErI % 3, saDuJoErI / 3);
        }
    }

    private void saDuJoErConfigurarTabla() {
        TableColumn<SaDuJoErGabinete, String> saDuJoErPieza = new TableColumn<>("Pieza");
        saDuJoErPieza.setCellValueFactory(saDuJoErD -> new ReadOnlyObjectWrapper<>(saDuJoErD.getValue().pieza() == null ? "-" : saDuJoErD.getValue().pieza()));
        saDuJoErPieza.setSortable(false);
        tablaReceptoras.getColumns().setAll(List.of(
                saDuJoErPieza,
                saDuJoErColumna("Puerto", SaDuJoErGabinete::puerto),
                saDuJoErColumna("Orden en el cable", SaDuJoErGabinete::orden),
                saDuJoErColumna("Columna", saDuJoErG -> saDuJoErG.columna() + 1),
                saDuJoErColumna("Fila", saDuJoErG -> saDuJoErG.fila() + 1),
                saDuJoErColumna("X (px)", SaDuJoErGabinete::x),
                saDuJoErColumna("Y (px)", SaDuJoErGabinete::y),
                saDuJoErColumna("Ancho (px)", SaDuJoErGabinete::anchoPx),
                saDuJoErColumna("Alto (px)", SaDuJoErGabinete::altoPx)));
        tablaReceptoras.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tablaReceptoras.setRowFactory(saDuJoErT -> new TableRow<>() {
            @Override
            protected void updateItem(SaDuJoErGabinete saDuJoErG, boolean saDuJoErVacio) {
                super.updateItem(saDuJoErG, saDuJoErVacio);
                setStyle(saDuJoErVacio || saDuJoErG == null ? "" : "-fx-border-color: transparent transparent transparent "
                        + SaDuJoErColoresPuerto.saDuJoErHex(saDuJoErG.puerto()) + "; -fx-border-width: 0 0 0 4;");
            }
        });
    }

    private static TableColumn<SaDuJoErGabinete, ?> saDuJoErColumna(String saDuJoErTitulo, Function<SaDuJoErGabinete, Integer> saDuJoErValor) {
        TableColumn<SaDuJoErGabinete, Integer> saDuJoErC = new TableColumn<>(saDuJoErTitulo);
        saDuJoErC.setCellValueFactory(saDuJoErD -> new ReadOnlyObjectWrapper<>(saDuJoErValor.apply(saDuJoErD.getValue())));
        saDuJoErC.setSortable(false);
        return saDuJoErC;
    }

    // ------------------------------------------------------------ acciones

    /** Lleva este proyecto a «Setear a mano» de la ventana principal. No escribe nada en la tarjeta. */
    @FXML
    private void saDuJoErSetearEsteProyecto() {
        if (resultado == null || actual == null) {
            notificador.saDuJoErError("Completa el módulo, las tarjetas y la forma del proyecto.");
            return;
        }
        estado.saDuJoErOrigenSeteoProperty().set(actual.getNombre() == null || actual.getNombre().isBlank()
                ? "sin nombre" : actual.getNombre());
        estado.saDuJoErResultadoSeteoProperty().set(resultado);
        estado.saDuJoErIrA("rango");
    }

    @FXML
    private void saDuJoErIrAConectar() {
        estado.saDuJoErIrA("conectar");
    }

    @FXML
    private void saDuJoErIrAFoto() {
        estado.saDuJoErIrA("foto");
    }

    @FXML
    private void saDuJoErGuardar() {
        try {
            actual = proyectos.saDuJoErGuardar(saDuJoErLeerFormulario());
            sinGuardar = false;
            saDuJoErActualizarEstado();
            estado.saDuJoErProyectosCambio();
            notificador.saDuJoErExito("Proyecto \"" + actual.getNombre() + "\" guardado");
        } catch (SaDuJoErNegocioException saDuJoErE) {
            notificador.saDuJoErError(saDuJoErE.getMessage());
        }
    }

    @FXML
    private void saDuJoErNuevo() {
        if (sinGuardar && !notificador.saDuJoErConfirmar("Proyecto nuevo",
                "Hay cambios sin guardar en \"" + actual.getNombre() + "\". Si continuas se pierden.")) {
            return;
        }
        try {
            saDuJoErCargar(proyectos.saDuJoErNuevo());
            txtNombre.requestFocus();
            txtNombre.selectAll();
        } catch (SaDuJoErNegocioException saDuJoErE) {
            notificador.saDuJoErError(saDuJoErE.getMessage());
        }
    }

    @FXML
    private void saDuJoErExportarInforme() {
        File saDuJoErF = saDuJoErElegirArchivo("Informe", "html", "Página web (*.html)");
        if (saDuJoErF == null) {
            return;
        }
        saDuJoErEscribir(saDuJoErF, exportador.saDuJoErInformeHtml(actual, resultado, saDuJoErPngMapa()).getBytes(StandardCharsets.UTF_8));
    }

    @FXML
    private void saDuJoErExportarImagen() {
        File saDuJoErF = saDuJoErElegirArchivo("Cableado", "png", "Imagen PNG (*.png)");
        if (saDuJoErF != null) {
            saDuJoErEscribir(saDuJoErF, saDuJoErPngMapa());
        }
    }

    @FXML
    private void saDuJoErExportarCsv() {
        File saDuJoErF = saDuJoErElegirArchivo("Receptoras", "csv", "CSV para Excel (*.csv)");
        if (saDuJoErF != null) {
            // BOM para que Excel lea bien las tildes
            saDuJoErEscribir(saDuJoErF, ("﻿" + exportador.saDuJoErCsvReceptoras(actual, resultado)).getBytes(StandardCharsets.UTF_8));
        }
    }

    @FXML
    private void saDuJoErExportarResolume() {
        File saDuJoErF = saDuJoErElegirArchivo("Resolume " + resultado.resolucionX() + "x" + resultado.resolucionY(), "png", "Imagen PNG (*.png)");
        if (saDuJoErF == null) {
            return;
        }
        // Imagen del tamaño exacto de la pantalla: en Resolume se carga como clip o se usa de guía
        // para colocar los slices en Advanced Output (1 píxel de la imagen = 1 LED).
        Canvas saDuJoErC = new Canvas(resultado.resolucionX(), resultado.resolucionY());
        GraphicsContext saDuJoErG = saDuJoErC.getGraphicsContext2D();
        saDuJoErG.setFill(Color.BLACK);
        saDuJoErG.fillRect(0, 0, saDuJoErC.getWidth(), saDuJoErC.getHeight());
        SaDuJoErVentanaPatron.saDuJoErPintarNumeros(saDuJoErG, resultado, 1);
        // contorno y nombre de cada slice (pieza) para ubicarlo en Advanced Output
        for (SaDuJoErExportadorService.SaDuJoErSlice saDuJoErS : exportador.saDuJoErSlices(actual, resultado)) {
            saDuJoErG.setStroke(Color.YELLOW);
            saDuJoErG.setLineWidth(Math.max(2, resultado.gabinetePxX() / 40.0));
            saDuJoErG.strokeRect(saDuJoErS.x() + 1, saDuJoErS.y() + 1, saDuJoErS.ancho() - 2, saDuJoErS.alto() - 2);
            if (actual.saDuJoErPorPiezas()) {
                double saDuJoErTam = Math.max(12, Math.min(saDuJoErS.ancho(), resultado.gabinetePxY()) * 0.22);
                saDuJoErG.setFont(javafx.scene.text.Font.font("System", javafx.scene.text.FontWeight.BOLD, saDuJoErTam));
                saDuJoErG.setTextAlign(javafx.scene.text.TextAlignment.CENTER);
                saDuJoErG.setTextBaseline(javafx.geometry.VPos.BOTTOM);
                saDuJoErG.setFill(Color.YELLOW);
                saDuJoErG.fillText(saDuJoErS.nombre(), saDuJoErS.x() + saDuJoErS.ancho() / 2.0, saDuJoErS.y() + saDuJoErS.alto() - 4);
            }
        }
        SnapshotParameters saDuJoErSp = new SnapshotParameters();
        saDuJoErSp.setFill(Color.BLACK);
        try (ByteArrayOutputStream saDuJoErOut = new ByteArrayOutputStream()) {
            ImageIO.write(SwingFXUtils.fromFXImage(saDuJoErC.snapshot(saDuJoErSp, null), null), "png", saDuJoErOut);
            saDuJoErEscribir(saDuJoErF, saDuJoErOut.toByteArray());
        } catch (IOException saDuJoErE) {
            notificador.saDuJoErError("No se pudo crear la imagen: " + saDuJoErE.getMessage());
        }
    }

    @FXML
    private void saDuJoErExportarSlices() {
        File saDuJoErF = saDuJoErElegirArchivo("Slices Resolume", "txt", "Texto (*.txt)");
        if (saDuJoErF != null) {
            saDuJoErEscribir(saDuJoErF, exportador.saDuJoErGuiaSlices(actual, resultado).getBytes(StandardCharsets.UTF_8));
        }
    }

    private byte[] saDuJoErPngMapa() {
        try (ByteArrayOutputStream saDuJoErOut = new ByteArrayOutputStream()) {
            ImageIO.write(SwingFXUtils.fromFXImage(mapa.saDuJoErImagen(1600, 900), null), "png", saDuJoErOut);
            return saDuJoErOut.toByteArray();
        } catch (IOException saDuJoErE) {
            notificador.saDuJoErError("No se pudo crear la imagen: " + saDuJoErE.getMessage());
            return null;
        }
    }

    private File saDuJoErElegirArchivo(String saDuJoErPrefijo, String saDuJoErExtension, String saDuJoErDescripcion) {
        FileChooser saDuJoErFc = new FileChooser();
        saDuJoErFc.setTitle("Exportar " + saDuJoErPrefijo.toLowerCase());
        String saDuJoErNombre = (saDuJoErPrefijo + " - " + actual.getNombre()).replaceAll("[\\\\/:*?\"<>|]", "_");
        saDuJoErFc.setInitialFileName(saDuJoErNombre + "." + saDuJoErExtension);
        saDuJoErFc.getExtensionFilters().add(new FileChooser.ExtensionFilter(saDuJoErDescripcion, "*." + saDuJoErExtension));
        File saDuJoErEscritorio = new File(System.getProperty("user.home"), "Desktop");
        saDuJoErFc.setInitialDirectory(saDuJoErEscritorio.isDirectory() ? saDuJoErEscritorio : new File(System.getProperty("user.home")));
        return saDuJoErFc.showSaveDialog(mapa.getScene().getWindow());
    }

    private void saDuJoErEscribir(File saDuJoErF, byte[] saDuJoErDatos) {
        if (saDuJoErDatos == null) {
            return;
        }
        try {
            Files.write(saDuJoErF.toPath(), saDuJoErDatos);
            notificador.saDuJoErExito("Guardado en " + saDuJoErF.getName());
            abridor.saDuJoErAbrir(saDuJoErF);
        } catch (IOException saDuJoErE) {
            notificador.saDuJoErError("No se pudo guardar: " + saDuJoErE.getMessage());
        }
    }
}
