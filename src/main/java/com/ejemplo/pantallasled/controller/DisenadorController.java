package com.ejemplo.pantallasled.controller;

import com.ejemplo.pantallasled.exception.NegocioException;
import com.ejemplo.pantallasled.model.*;
import com.ejemplo.pantallasled.service.CalculadoraPantalla;
import com.ejemplo.pantallasled.service.CatalogoService;
import com.ejemplo.pantallasled.service.ExportadorService;
import com.ejemplo.pantallasled.service.ProyectoService;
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
public class DisenadorController {

    private final CatalogoService catalogo;
    private final ProyectoService proyectos;
    private final CalculadoraPantalla calculadora;
    private final ExportadorService exportador;
    private final EstadoSesion estado;
    private final Notificador notificador;
    private final AbridorArchivos abridor;

    @FXML private Label lblEstado;
    @FXML private TextField txtNombre;
    @FXML private TextField txtCliente;
    @FXML private ComboBox<Modulo> cbModulo;
    @FXML private Label lblFicha;
    @FXML private Spinner<Double> spAncho;
    @FXML private Spinner<Double> spAlto;
    @FXML private Spinner<Integer> spModX;
    @FXML private Spinner<Integer> spModY;
    @FXML private Label lblGabinete;
    @FXML private ComboBox<TarjetaEmisora> cbEmisora;
    @FXML private ComboBox<TarjetaReceptora> cbReceptora;
    @FXML private ComboBox<SentidoCableado> cbSentido;
    @FXML private ComboBox<Esquina> cbEsquina;
    @FXML private ComboBox<Integer> cbVoltaje;
    @FXML private TextArea txtNotas;
    @FXML private GridPane gridKpis;
    @FXML private ToggleButton tgAtras;
    @FXML private MapaCableado mapa;
    @FXML private FlowPane leyenda;
    @FXML private Label lblInfoGabinete;
    @FXML private VBox boxAlertas;
    @FXML private VBox boxPasos;
    @FXML private TableView<Gabinete> tablaReceptoras;
    @FXML private GridPane gridMateriales;
    @FXML private EditorPiezas editorPiezas;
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

    private Proyecto actual;
    private ResultadoPantalla resultado;
    private boolean cargando;
    private boolean sinGuardar;

    @FXML
    public void initialize() {
        Spinners.decimal(spAncho, 0.1, 200, 3, 0.1);
        Spinners.decimal(spAlto, 0.1, 100, 2, 0.1);
        Spinners.entero(spModX, 1, 20, 2);
        Spinners.entero(spModY, 1, 20, 2);
        cbSentido.getItems().setAll(SentidoCableado.values());
        cbEsquina.getItems().setAll(Esquina.values());
        cbVoltaje.getItems().setAll(220, 110, 380);
        cbVoltaje.setConverter(new StringConverter<>() {
            @Override
            public String toString(Integer v) {
                return v == null ? "" : v + " V";
            }

            @Override
            public Integer fromString(String s) {
                return Integer.parseInt(s.replace("V", "").trim());
            }
        });
        configurarTabla();
        cargarCatalogo();

        // Cualquier cambio en el formulario recalcula todo
        for (var campo : List.of(txtNombre.textProperty(), txtCliente.textProperty(), txtNotas.textProperty(),
                spAncho.getEditor().textProperty(), spAlto.getEditor().textProperty(),
                spModX.getEditor().textProperty(), spModY.getEditor().textProperty())) {
            campo.addListener((o, a, b) -> alCambiar());
        }
        for (var combo : List.of(cbModulo, cbEmisora, cbReceptora, cbSentido, cbEsquina, cbVoltaje)) {
            combo.valueProperty().addListener((o, a, b) -> alCambiar());
        }
        for (var sp : List.of(spAncho, spAlto)) {
            sp.valueProperty().addListener((o, a, b) -> alCambiar());
        }
        for (var sp : List.of(spModX, spModY)) {
            sp.valueProperty().addListener((o, a, b) -> alCambiar());
        }
        tgAtras.selectedProperty().addListener((o, a, b) -> dibujarMapa());
        configurarPasos();
        editorPiezas.setAlCambiar(this::alCambiar);
        // las plantillas parten de la pantalla rectangular que se ve ahora
        editorPiezas.setPiezaBase(() -> Pieza.builder().nombre("Main")
                .ancho(resultado == null ? 4 : resultado.columnas())
                .alto(resultado == null ? 3 : resultado.filas())
                .entrada(cbEsquina.getValue()).sentido(cbSentido.getValue()).build());
        mapa.setAlPasarEncima(this::mostrarGabinete);

        estado.abrirProperty().addListener((o, a, p) -> {
            if (p != null) {
                cargar(p);
            }
        });
        estado.versionCatalogoProperty().addListener((o, a, b) -> {
            cargarCatalogo();
            recalcular();
        });

        List<Proyecto> guardados = proyectos.listar(null);
        cargar(guardados.isEmpty() ? proyectos.nuevo() : guardados.get(0));
    }

    // ------------------------------------------------------------ formulario

    private void cargarCatalogo() {
        boolean antes = cargando;
        cargando = true;
        Modulo m = cbModulo.getValue();
        TarjetaEmisora e = cbEmisora.getValue();
        TarjetaReceptora r = cbReceptora.getValue();
        cbModulo.getItems().setAll(catalogo.listarModulos());
        cbEmisora.getItems().setAll(catalogo.listarEmisoras());
        cbReceptora.getItems().setAll(catalogo.listarReceptoras());
        seleccionar(cbModulo, m);
        seleccionar(cbEmisora, e);
        seleccionar(cbReceptora, r);
        cargando = antes;
        if (!cargando && actual != null) {
            actual = leerFormulario();
        }
    }

    private static <T> void seleccionar(ComboBox<T> combo, T valor) {
        if (valor == null) {
            return;
        }
        // Se busca el elemento recargado de la base de datos (mismo id, datos nuevos)
        combo.getItems().stream().filter(valor::equals).findFirst()
                .ifPresentOrElse(combo::setValue, () -> combo.setValue(combo.getItems().isEmpty() ? null : combo.getItems().get(0)));
    }

    private void cargar(Proyecto p) {
        cargando = true;
        actual = p;
        txtNombre.setText(p.getNombre());
        txtCliente.setText(p.getCliente() == null ? "" : p.getCliente());
        seleccionar(cbModulo, p.getModulo());
        seleccionar(cbEmisora, p.getEmisora());
        seleccionar(cbReceptora, p.getReceptora());
        spAncho.getValueFactory().setValue(p.getAnchoDeseadoM());
        spAlto.getValueFactory().setValue(p.getAltoDeseadoM());
        spModX.getValueFactory().setValue(p.getModulosAncho());
        spModY.getValueFactory().setValue(p.getModulosAlto());
        cbSentido.setValue(p.getSentido());
        cbEsquina.setValue(p.getEsquina());
        cbVoltaje.setValue(p.getVoltaje());
        txtNotas.setText(p.getNotas() == null ? "" : p.getNotas());
        editorPiezas.setPiezas(ProyectoService.copiarPiezas(p.getPiezas()));
        cargando = false;
        sinGuardar = false;
        actual = leerFormulario();
        recalcular();
    }

    private Proyecto leerFormulario() {
        return actual.toBuilder()
                .nombre(txtNombre.getText())
                .cliente(txtCliente.getText())
                .modulo(cbModulo.getValue())
                .emisora(cbEmisora.getValue())
                .receptora(cbReceptora.getValue())
                .anchoDeseadoM(Spinners.leerDecimal(spAncho))
                .altoDeseadoM(Spinners.leerDecimal(spAlto))
                .modulosAncho(Spinners.leerEntero(spModX))
                .modulosAlto(Spinners.leerEntero(spModY))
                .sentido(cbSentido.getValue())
                .esquina(cbEsquina.getValue())
                .voltaje(cbVoltaje.getValue() == null ? 220 : cbVoltaje.getValue())
                .notas(txtNotas.getText())
                .piezas(ProyectoService.copiarPiezas(editorPiezas.getPiezas()))
                .build();
    }

    private void alCambiar() {
        if (cargando || actual == null) {
            return;
        }
        actual = leerFormulario();
        sinGuardar = true;
        recalcular();
    }

    // ------------------------------------------------------------ resultados

    private void recalcular() {
        if (actual == null || actual.getModulo() == null || actual.getEmisora() == null
                || actual.getReceptora() == null || actual.getSentido() == null || actual.getEsquina() == null) {
            return;
        }
        resultado = calculadora.calcular(actual);
        estado.proyectoActualProperty().set(actual);
        estado.resultadoActualProperty().set(resultado);
        Modulo m = actual.getModulo();
        lblFicha.setText(m.getAnchoMm() + " x " + m.getAltoMm() + " mm  |  " + m.getPixelesX() + " x " + m.getPixelesY()
                + " px\nEscaneo " + m.getEscaneo() + "  |  Chip " + m.getChip() + "  |  " + m.getAmbiente());
        lblGabinete.setText("Gabinete: " + resultado.gabineteMmX() + " x " + resultado.gabineteMmY() + " mm  |  "
                + resultado.gabinetePxX() + " x " + resultado.gabinetePxY() + " px");
        boolean porPiezas = actual.porPiezas();
        boxRectangular.setVisible(!porPiezas);
        boxRectangular.setManaged(!porPiezas);
        lblModoPiezas.setVisible(porPiezas);
        lblModoPiezas.setManaged(porPiezas);
        editorPiezas.mostrar(resultado);
        actualizarEstado();
        mostrarResumen();
        mostrarKpis();
        dibujarMapa();
        mostrarAlertas();
        mostrarPasos();
        tablaReceptoras.getItems().setAll(resultado.recorrido());
        mostrarMateriales();
    }

    private void actualizarEstado() {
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

    private void mostrarKpis() {
        ResultadoPantalla r = resultado;
        gridKpis.getChildren().clear();
        gridKpis.getColumnConstraints().clear();
        long errores = r.alertas().stream().filter(a -> a.nivel() == NivelAlerta.ERROR).count();
        Object[][] datos = {
                {r.resolucionX() + " x " + r.resolucionY(), "Resolución (px)", Feather.MONITOR, false},
                {Formatos.dos(r.anchoRealM()) + " x " + Formatos.dos(r.altoRealM()) + " m", "Medida real", Feather.MAXIMIZE, false},
                {String.valueOf(r.gabinetes()), "Gabinetes (" + r.gabinetePxX() + " x " + r.gabinetePxY() + " px)", Feather.GRID, false},
                {r.puertosUsados() + " de " + r.puertosDisponibles(), "Puertos de red", Feather.SHARE_2,
                        r.puertosUsados() > r.puertosDisponibles()},
                {errores == 0 ? "Todo bien" : errores + (errores == 1 ? " error" : " errores"),
                        errores == 0 ? "Revisión" : "Mira la revisión (paso 2)",
                        errores == 0 ? Feather.CHECK_CIRCLE : Feather.ALERT_OCTAGON, errores > 0},
        };
        for (int i = 0; i < datos.length; i++) {
            ColumnConstraints cc = new ColumnConstraints();
            cc.setPercentWidth(100.0 / datos.length);
            gridKpis.getColumnConstraints().add(cc);
            Label valor = new Label((String) datos[i][0]);
            valor.getStyleClass().add("kpi-valor");
            Label etiqueta = new Label((String) datos[i][1], new FontIcon((Feather) datos[i][2]));
            etiqueta.getStyleClass().add("kpi-etiqueta");
            VBox tile = new VBox(2, valor, etiqueta);
            tile.getStyleClass().add("kpi");
            if ((boolean) datos[i][3]) {
                tile.getStyleClass().add("kpi-error");
            }
            gridKpis.add(tile, i, 0);
        }
    }

    // ------------------------------------------------------------ asistente de pasos

    private void configurarPasos() {
        ToggleGroup vista = new ToggleGroup();
        tgVerMapa.setToggleGroup(vista);
        tgVerEditor.setToggleGroup(vista);
        // que siempre quede una vista elegida
        vista.selectedToggleProperty().addListener((o, antes, ahora) -> {
            if (ahora == null) {
                vista.selectToggle(antes);
            }
        });
        vistaMapa.visibleProperty().bind(tgVerMapa.selectedProperty());
        editorPiezas.visibleProperty().bind(tgVerEditor.selectedProperty());
        tgAtras.visibleProperty().bind(tgVerMapa.selectedProperty());
        tabsResultado.getSelectionModel().selectedIndexProperty().addListener((o, a, b) -> actualizarBarraPasos());
        actualizarBarraPasos();
    }

    private void actualizarBarraPasos() {
        int i = tabsResultado.getSelectionModel().getSelectedIndex();
        boolean esPaso = i >= 0 && i < PASOS;
        btnAnterior.setDisable(i <= 0);
        btnSiguiente.setDisable(i >= PASOS - 1);
        btnSiguiente.setVisible(esPaso);
        btnAnterior.setVisible(esPaso);
        lblPaso.setText(esPaso ? AYUDA_PASOS[i] : "Datos extra. Vuelve a los pasos con las pestañas de arriba.");
    }

    @FXML
    private void pasoAnterior() {
        tabsResultado.getSelectionModel().selectPrevious();
    }

    @FXML
    private void pasoSiguiente() {
        int i = tabsResultado.getSelectionModel().getSelectedIndex();
        if (i < PASOS - 1) {
            tabsResultado.getSelectionModel().select(i + 1);
        }
    }

    private void mostrarResumen() {
        ResultadoPantalla r = resultado;
        StringBuilder sb = new StringBuilder();
        sb.append(actual.getModulo().getNombre()).append(", gabinete de ").append(r.gabinetePxX()).append(" x ")
                .append(r.gabinetePxY()).append(" px (").append(actual.getModulosAncho()).append(" x ")
                .append(actual.getModulosAlto()).append(" módulos).\n");
        if (actual.porPiezas()) {
            sb.append(actual.getPiezas().size()).append(" piezas: ");
            for (int i = 0; i < actual.getPiezas().size(); i++) {
                Pieza z = actual.getPiezas().get(i);
                sb.append(i == 0 ? "" : " → ").append(z.getNombre()).append(" ").append(z.getAncho()).append("x").append(z.getAlto());
            }
            sb.append(".\n");
        } else {
            sb.append(r.columnas()).append(" columnas x ").append(r.filas()).append(" filas de gabinetes.\n");
        }
        sb.append(r.gabinetes()).append(" receptoras ").append(actual.getReceptora().getNombre()).append(" en ")
                .append(r.puertosUsados()).append(r.puertosUsados() == 1 ? " puerto" : " puertos").append(" de la ")
                .append(actual.getEmisora().getNombre()).append(": ");
        int[] porPuerto = r.gabinetesPorPuerto();
        for (int i = 0; i < porPuerto.length; i++) {
            sb.append(i == 0 ? "" : ", ").append("puerto ").append(i + 1).append(" = ").append(porPuerto[i]);
        }
        sb.append(".\nAl buscar la tarjeta (arriba), la app compara estos números con lo que realmente está conectado.");
        lblResumen.setText(sb.toString());
    }

    private void dibujarMapa() {
        if (resultado == null) {
            return;
        }
        mapa.mostrar(resultado, actual.getModulosAncho(), actual.getModulosAlto(), tgAtras.isSelected(), actual.getPiezas());
        leyenda.getChildren().clear();
        int[] porPuerto = resultado.gabinetesPorPuerto();
        for (int i = 0; i < porPuerto.length; i++) {
            Rectangle cuadro = new Rectangle(11, 11, ColoresPuerto.color(i + 1));
            cuadro.setArcWidth(4);
            cuadro.setArcHeight(4);
            Label l = new Label("Puerto " + (i + 1) + ": " + porPuerto[i] + " gab.", cuadro);
            l.getStyleClass().add("texto-suave");
            leyenda.getChildren().add(l);
        }
        Label inicio = new Label("Círculo blanco = donde entra el cable");
        inicio.getStyleClass().add("texto-suave");
        leyenda.getChildren().add(inicio);
        mostrarGabinete(null);
    }

    private void mostrarGabinete(Gabinete g) {
        if (g == null) {
            lblInfoGabinete.setText("Pasa el ratón sobre un gabinete para ver su posición.");
            return;
        }
        lblInfoGabinete.setText("Puerto " + g.puerto() + ", gabinete " + g.orden() + " del cable  |  "
                + g.ubicacion() + "  |  NovaLCT: X = " + g.x() + ", Y = " + g.y()
                + ", tamaño " + g.anchoPx() + " x " + g.altoPx());
    }

    private void mostrarAlertas() {
        boxAlertas.getChildren().clear();
        // primero errores, luego avisos y al final lo que esta bien
        resultado.alertas().stream()
                .sorted((a, b) -> b.nivel().compareTo(a.nivel()))
                .forEach(a -> {
                    Feather icono = switch (a.nivel()) {
                        case OK -> Feather.CHECK_CIRCLE;
                        case AVISO -> Feather.ALERT_TRIANGLE;
                        case ERROR -> Feather.X_OCTAGON;
                    };
                    Label l = new Label(a.mensaje(), new FontIcon(icono));
                    l.setWrapText(true);
                    l.setMaxWidth(Double.MAX_VALUE);
                    l.getStyleClass().addAll("alerta", "alerta-" + a.nivel().name().toLowerCase());
                    boxAlertas.getChildren().add(l);
                });
    }

    private void mostrarPasos() {
        boxPasos.getChildren().clear();
        int n = 1;
        for (PasoNovaLct paso : resultado.pasos()) {
            Label numero = new Label(String.valueOf(n++));
            numero.getStyleClass().add("paso-número");
            Label titulo = new Label(paso.titulo());
            titulo.getStyleClass().add("paso-titulo");
            Label detalle = new Label(paso.detalle());
            detalle.setWrapText(true);
            detalle.getStyleClass().add("texto-suave");
            FlowPane valores = new FlowPane(8, 6);
            for (String v : paso.valores()) {
                Button chip = new Button(v, new FontIcon(Feather.COPY));
                chip.getStyleClass().add("chip-valor");
                chip.setContentDisplay(ContentDisplay.RIGHT);
                chip.setTooltip(new Tooltip("Copiar el valor"));
                chip.setOnAction(e -> copiar(v));
                valores.getChildren().add(chip);
            }
            VBox cuerpo = new VBox(4, titulo, detalle);
            if (!valores.getChildren().isEmpty()) {
                cuerpo.getChildren().add(valores);
            }
            HBox.setHgrow(cuerpo, Priority.ALWAYS);
            HBox fila = new HBox(12, numero, cuerpo);
            fila.setAlignment(Pos.TOP_LEFT);
            fila.getStyleClass().add("tarjeta");
            boxPasos.getChildren().add(fila);
        }
        Label nota = new Label("Los nombres de los menús son los de NovaLCT 5.x en espanol; en otras versiones pueden "
                + "cambiar un poco. Los valores de las tarjetas son de referencia: revisa la ficha de tu modelo.");
        nota.setWrapText(true);
        nota.getStyleClass().add("texto-suave");
        boxPasos.getChildren().add(nota);
    }

    private void copiar(String valor) {
        String soloValor = valor.contains("=") ? valor.substring(valor.indexOf('=') + 1).trim() : valor;
        ClipboardContent c = new ClipboardContent();
        c.putString(soloValor);
        Clipboard.getSystemClipboard().setContent(c);
        notificador.info("Copiado: " + soloValor);
    }

    private void mostrarMateriales() {
        ResultadoPantalla r = resultado;
        Modulo m = actual.getModulo();
        gridMateriales.getChildren().clear();
        gridMateriales.getColumnConstraints().clear();
        for (int i = 0; i < 3; i++) {
            ColumnConstraints cc = new ColumnConstraints();
            cc.setPercentWidth(100 / 3.0);
            gridMateriales.getColumnConstraints().add(cc);
        }
        double densidad = 1_000_000 / (m.getPitch() * m.getPitch());
        Object[][] items = {
                {Feather.MAXIMIZE_2, Formatos.dos(r.areaM2()) + " m²", "Área de la pantalla"},
                {Feather.MONITOR, Formatos.entero(r.totalPixeles()), "Píxeles en total (" + Formatos.entero(densidad) + " px/m²)"},
                {Feather.GRID, r.modulos() + " módulos", m.getNombre() + " (" + actual.getModulosAncho() + " x "
                        + actual.getModulosAlto() + " por gabinete)"},
                {Feather.CPU, r.gabinetes() + " receptoras", actual.getReceptora().getNombre() + ", una por gabinete"},
                {Feather.SHARE_2, r.gabinetes() + " cables de red", r.puertosUsados() + " largos desde la emisora + "
                        + (r.gabinetes() - r.puertosUsados()) + " cortos entre gabinetes"},
                {Feather.BATTERY_CHARGING, r.fuentesTotales() + " fuentes 5 V", r.fuentesPorGabinete()
                        + " por gabinete (5 V 40 A, cargadas al 80 %)"},
                {Feather.ZAP, Formatos.potencia(r.consumoMaxW()), "Consumo máximo (todo blanco al 100 %)"},
                {Feather.ZAP_OFF, Formatos.potencia(r.consumoPromW()), "Consumo promedio con video"},
                {Feather.ACTIVITY, Formatos.uno(r.corrienteMaxA()) + " A", "Corriente máxima a " + actual.getVoltaje() + " V"},
                {Feather.TOGGLE_RIGHT, r.circuitos16A() + " circuitos", "Llaves térmicas de 16 A recomendadas"},
                {Feather.CLOCK, Formatos.uno(r.consumoPromW() * 8 / 1000) + " kWh", "Energía en 8 horas de uso"},
                {Feather.PACKAGE, Formatos.uno(r.pesoKg()) + " kg", "Peso de los módulos (sin estructura)"},
                {Feather.EYE, Formatos.uno(r.distanciaMinM()) + " m", "Distancia mínima de visión (ideal desde "
                        + Formatos.uno(r.distanciaOptimaM()) + " m)"},
                {Feather.SUN, Formatos.entero(m.getBrilloNits()) + " nits", "Brillo del módulo (" + m.getAmbiente() + ")"},
        };
        for (int i = 0; i < items.length; i++) {
            FontIcon icono = new FontIcon((Feather) items[i][0]);
            icono.getStyleClass().add("icono-material");
            Label valor = new Label((String) items[i][1]);
            valor.getStyleClass().add("kpi-valor");
            Label texto = new Label((String) items[i][2]);
            texto.setWrapText(true);
            texto.getStyleClass().add("texto-suave");
            VBox info = new VBox(2, valor, texto);
            HBox tarjeta = new HBox(12, icono, info);
            tarjeta.getStyleClass().add("tarjeta");
            tarjeta.setAlignment(Pos.CENTER_LEFT);
            tarjeta.setMaxWidth(Double.MAX_VALUE);
            GridPane.setFillWidth(tarjeta, true);
            gridMateriales.add(tarjeta, i % 3, i / 3);
        }
    }

    private void configurarTabla() {
        TableColumn<Gabinete, String> pieza = new TableColumn<>("Pieza");
        pieza.setCellValueFactory(d -> new ReadOnlyObjectWrapper<>(d.getValue().pieza() == null ? "-" : d.getValue().pieza()));
        pieza.setSortable(false);
        tablaReceptoras.getColumns().setAll(List.of(
                pieza,
                columna("Puerto", Gabinete::puerto),
                columna("Orden en el cable", Gabinete::orden),
                columna("Columna", g -> g.columna() + 1),
                columna("Fila", g -> g.fila() + 1),
                columna("X (px)", Gabinete::x),
                columna("Y (px)", Gabinete::y),
                columna("Ancho (px)", Gabinete::anchoPx),
                columna("Alto (px)", Gabinete::altoPx)));
        tablaReceptoras.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        tablaReceptoras.setRowFactory(t -> new TableRow<>() {
            @Override
            protected void updateItem(Gabinete g, boolean vacio) {
                super.updateItem(g, vacio);
                setStyle(vacio || g == null ? "" : "-fx-border-color: transparent transparent transparent "
                        + ColoresPuerto.hex(g.puerto()) + "; -fx-border-width: 0 0 0 4;");
            }
        });
    }

    private static TableColumn<Gabinete, ?> columna(String titulo, Function<Gabinete, Integer> valor) {
        TableColumn<Gabinete, Integer> c = new TableColumn<>(titulo);
        c.setCellValueFactory(d -> new ReadOnlyObjectWrapper<>(valor.apply(d.getValue())));
        c.setSortable(false);
        return c;
    }

    // ------------------------------------------------------------ acciones

    /** Lleva este proyecto a «Setear a mano» de la ventana principal. No escribe nada en la tarjeta. */
    @FXML
    private void setearEsteProyecto() {
        if (resultado == null || actual == null) {
            notificador.error("Completa el módulo, las tarjetas y la forma del proyecto.");
            return;
        }
        estado.origenSeteoProperty().set(actual.getNombre() == null || actual.getNombre().isBlank()
                ? "sin nombre" : actual.getNombre());
        estado.resultadoSeteoProperty().set(resultado);
        estado.irA("rango");
    }

    @FXML
    private void irAConectar() {
        estado.irA("conectar");
    }

    @FXML
    private void irAFoto() {
        estado.irA("foto");
    }

    @FXML
    private void guardar() {
        try {
            actual = proyectos.guardar(leerFormulario());
            sinGuardar = false;
            actualizarEstado();
            estado.proyectosCambio();
            notificador.exito("Proyecto \"" + actual.getNombre() + "\" guardado");
        } catch (NegocioException e) {
            notificador.error(e.getMessage());
        }
    }

    @FXML
    private void nuevo() {
        if (sinGuardar && !notificador.confirmar("Proyecto nuevo",
                "Hay cambios sin guardar en \"" + actual.getNombre() + "\". Si continuas se pierden.")) {
            return;
        }
        try {
            cargar(proyectos.nuevo());
            txtNombre.requestFocus();
            txtNombre.selectAll();
        } catch (NegocioException e) {
            notificador.error(e.getMessage());
        }
    }

    @FXML
    private void exportarInforme() {
        File f = elegirArchivo("Informe", "html", "Página web (*.html)");
        if (f == null) {
            return;
        }
        escribir(f, exportador.informeHtml(actual, resultado, pngMapa()).getBytes(StandardCharsets.UTF_8));
    }

    @FXML
    private void exportarImagen() {
        File f = elegirArchivo("Cableado", "png", "Imagen PNG (*.png)");
        if (f != null) {
            escribir(f, pngMapa());
        }
    }

    @FXML
    private void exportarCsv() {
        File f = elegirArchivo("Receptoras", "csv", "CSV para Excel (*.csv)");
        if (f != null) {
            // BOM para que Excel lea bien las tildes
            escribir(f, ("﻿" + exportador.csvReceptoras(actual, resultado)).getBytes(StandardCharsets.UTF_8));
        }
    }

    @FXML
    private void exportarResolume() {
        File f = elegirArchivo("Resolume " + resultado.resolucionX() + "x" + resultado.resolucionY(), "png", "Imagen PNG (*.png)");
        if (f == null) {
            return;
        }
        // Imagen del tamaño exacto de la pantalla: en Resolume se carga como clip o se usa de guía
        // para colocar los slices en Advanced Output (1 píxel de la imagen = 1 LED).
        Canvas c = new Canvas(resultado.resolucionX(), resultado.resolucionY());
        GraphicsContext g = c.getGraphicsContext2D();
        g.setFill(Color.BLACK);
        g.fillRect(0, 0, c.getWidth(), c.getHeight());
        VentanaPatron.pintarNumeros(g, resultado, 1);
        // contorno y nombre de cada slice (pieza) para ubicarlo en Advanced Output
        for (ExportadorService.Slice s : exportador.slices(actual, resultado)) {
            g.setStroke(Color.YELLOW);
            g.setLineWidth(Math.max(2, resultado.gabinetePxX() / 40.0));
            g.strokeRect(s.x() + 1, s.y() + 1, s.ancho() - 2, s.alto() - 2);
            if (actual.porPiezas()) {
                double tam = Math.max(12, Math.min(s.ancho(), resultado.gabinetePxY()) * 0.22);
                g.setFont(javafx.scene.text.Font.font("System", javafx.scene.text.FontWeight.BOLD, tam));
                g.setTextAlign(javafx.scene.text.TextAlignment.CENTER);
                g.setTextBaseline(javafx.geometry.VPos.BOTTOM);
                g.setFill(Color.YELLOW);
                g.fillText(s.nombre(), s.x() + s.ancho() / 2.0, s.y() + s.alto() - 4);
            }
        }
        SnapshotParameters sp = new SnapshotParameters();
        sp.setFill(Color.BLACK);
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ImageIO.write(SwingFXUtils.fromFXImage(c.snapshot(sp, null), null), "png", out);
            escribir(f, out.toByteArray());
        } catch (IOException e) {
            notificador.error("No se pudo crear la imagen: " + e.getMessage());
        }
    }

    @FXML
    private void exportarSlices() {
        File f = elegirArchivo("Slices Resolume", "txt", "Texto (*.txt)");
        if (f != null) {
            escribir(f, exportador.guiaSlices(actual, resultado).getBytes(StandardCharsets.UTF_8));
        }
    }

    private byte[] pngMapa() {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            ImageIO.write(SwingFXUtils.fromFXImage(mapa.imagen(1600, 900), null), "png", out);
            return out.toByteArray();
        } catch (IOException e) {
            notificador.error("No se pudo crear la imagen: " + e.getMessage());
            return null;
        }
    }

    private File elegirArchivo(String prefijo, String extension, String descripcion) {
        FileChooser fc = new FileChooser();
        fc.setTitle("Exportar " + prefijo.toLowerCase());
        String nombre = (prefijo + " - " + actual.getNombre()).replaceAll("[\\\\/:*?\"<>|]", "_");
        fc.setInitialFileName(nombre + "." + extension);
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter(descripcion, "*." + extension));
        File escritorio = new File(System.getProperty("user.home"), "Desktop");
        fc.setInitialDirectory(escritorio.isDirectory() ? escritorio : new File(System.getProperty("user.home")));
        return fc.showSaveDialog(mapa.getScene().getWindow());
    }

    private void escribir(File f, byte[] datos) {
        if (datos == null) {
            return;
        }
        try {
            Files.write(f.toPath(), datos);
            notificador.exito("Guardado en " + f.getName());
            abridor.abrir(f);
        } catch (IOException e) {
            notificador.error("No se pudo guardar: " + e.getMessage());
        }
    }
}
