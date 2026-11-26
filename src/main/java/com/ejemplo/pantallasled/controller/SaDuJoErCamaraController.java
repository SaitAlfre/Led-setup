package com.ejemplo.pantallasled.controller;

import com.ejemplo.pantallasled.camara.SaDuJoErAnalizadorFotos;
import com.ejemplo.pantallasled.camara.SaDuJoErAnalizadorFotos.SaDuJoErResultado;
import com.ejemplo.pantallasled.camara.SaDuJoErCamaraWeb;
import com.ejemplo.pantallasled.camara.SaDuJoErCasilla;
import com.ejemplo.pantallasled.camara.SaDuJoErDestello;
import com.ejemplo.pantallasled.camara.SaDuJoErDetectorMarcas;
import com.ejemplo.pantallasled.camara.SaDuJoErDetectorMarcas.SaDuJoErMarca;
import com.ejemplo.pantallasled.camara.SaDuJoErDibujoPatron;
import com.ejemplo.pantallasled.camara.SaDuJoErMapaDesdeCeldas;
import com.ejemplo.pantallasled.camara.SaDuJoErPantallasGuardadasService;
import com.ejemplo.pantallasled.camara.SaDuJoErPlanNumeracion;
import com.ejemplo.pantallasled.camara.SaDuJoErPlanNumeracion.SaDuJoErNumeracion;
import com.ejemplo.pantallasled.model.SaDuJoErPantallaGuardada;
import com.ejemplo.pantallasled.service.SaDuJoErTarjetaNovastarService;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErInfoTarjeta;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErPlanSeteo;
import com.ejemplo.pantallasled.tarjeta.SaDuJoErResultadoSeteo;
import com.ejemplo.pantallasled.ui.SaDuJoErEstadoSesion;
import com.ejemplo.pantallasled.ui.SaDuJoErNotificador;
import com.ejemplo.pantallasled.ui.SaDuJoErVentanaNumeracion;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.Slider;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextInputDialog;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;
import javafx.stage.FileChooser;
import javafx.stage.Screen;
import javafx.util.StringConverter;
import lombok.RequiredArgsConstructor;
import org.opencv.core.Mat;
import org.opencv.core.Point;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Paso 3, "Detectar con cámara": numera los gabinetes en el LED, analiza una o varias fotos y setea el mapa que
 * salio, sin dibujar la pantalla. Todo local y sin internet. Lo que se escribe en la tarjeta pasa por el mismo
 * servicio que "Setear" (respaldo, solo RAM, relectura, vuelta atras, guardas de 650 000 px) y siempre con la
 * confirmacion del usuario.
 */
@Component
@RequiredArgsConstructor
public class SaDuJoErCamaraController {

    private static final Logger LOG = LoggerFactory.getLogger(SaDuJoErCamaraController.class);
    /** Niveles de gris de la rafaga con webcam: alguno se ve bien aunque haya sol o el brillo este alto. */
    private static final int[] GRISES_RAFAGA = {230, 180, 140, 110, 80};

    private final SaDuJoErTarjetaNovastarService tarjetas;
    private final SaDuJoErPantallasGuardadasService guardadas;
    private final SaDuJoErEstadoSesion estado;
    private final SaDuJoErNotificador notificador;
    private final SaDuJoErVentanaNumeracion ventana;

    @FXML private Label lblEstadoCamara;
    @FXML private ComboBox<Screen> cbMonitorLed;
    @FXML private ComboBox<Integer> cbWebcam;
    @FXML private Slider sldGris;
    @FXML private VBox boxGuardadas;
    @FXML private ComboBox<SaDuJoErPantallaGuardada> cbGuardadas;
    @FXML private Button btnSetearGuardada;
    @FXML private Button btnNumerar;
    @FXML private Button btnWebcam;
    @FXML private Button btnAbrirFotos;
    @FXML private Button btnDestello;
    @FXML private Button btnSetearMapa;
    @FXML private Button btnGuardarCamara;
    @FXML private Button btnGuardarPantalla;
    @FXML private Button btnCancelarCamara;
    @FXML private CheckBox chkNoProbadoCamara;
    @FXML private ComboBox<Integer> cbFaltantes;
    @FXML private javafx.scene.layout.HBox boxColocar;
    @FXML private Label lblResultado;
    @FXML private VBox boxAvisosCamara;
    @FXML private Canvas lienzoMapa;
    @FXML private ProgressIndicator progresoCamara;
    @FXML private TextArea txtRegistroCamara;
    @FXML private javafx.scene.control.TitledPane paneDetallesCamara;

    private SaDuJoErNumeracion numeracion;
    private Path respaldoOriginal;
    private final List<List<SaDuJoErMarca>> fotos = new ArrayList<>();
    private int fotoWebcam = -1;
    private SaDuJoErResultado resultado;
    private SaDuJoErPlanSeteo planAplicado;
    private Path respaldoAplicado;
    private Map<String, int[]> posicionesAplicadas;
    private boolean ocupado;
    /** true mientras la ventana del LED muestra la numeración (no la comprobación ni el destello). */
    private boolean muestraNumeracion;

    @FXML
    public void initialize() {
        saDuJoErCargarMonitores();
        cbWebcam.getItems().setAll(0, 1, 2, 3);
        cbWebcam.setConverter(saDuJoErConvertidor(saDuJoErI -> "Cámara " + (saDuJoErI + 1)));
        cbWebcam.setValue(0);
        cbGuardadas.setConverter(saDuJoErConvertidor(saDuJoErP -> saDuJoErP.getNombre() + " (" + saDuJoErP.getGabinetesAncho() + "×"
                + saDuJoErP.getGabinetesAlto() + " gabinetes)"));
        // «Colocar a mano» solo se muestra cuando la foto dejó gabinetes sin ubicar.
        paneDetallesCamara.visibleProperty().bind(txtRegistroCamara.visibleProperty());
        paneDetallesCamara.managedProperty().bind(txtRegistroCamara.visibleProperty());
        boxColocar.visibleProperty().bind(javafx.beans.binding.Bindings.isNotEmpty(cbFaltantes.getItems()));
        boxColocar.managedProperty().bind(boxColocar.visibleProperty());
        cbFaltantes.setConverter(saDuJoErConvertidor(saDuJoErId -> numeracion == null || !numeracion.saDuJoErPorMarca().containsKey(saDuJoErId)
                ? String.valueOf(saDuJoErId) : numeracion.saDuJoErPorMarca().get(saDuJoErId).saDuJoErEtiqueta()));
        estado.saDuJoErTarjetaProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErT) -> saDuJoErTarjetaCambio());
        chkNoProbadoCamara.selectedProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErB) -> saDuJoErBotones());
        cbMonitorLed.valueProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErB) -> saDuJoErBotones());
        cbGuardadas.valueProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErB) -> saDuJoErBotones());
        // Cambiar el gris con la numeración en pantalla solo redibuja el VIDEO: no vuelve a escribir la tarjeta
        sldGris.valueProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErB) -> {
            if (!sldGris.isValueChanging()) {
                saDuJoErRedibujarGris();
            }
        });
        sldGris.valueChangingProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErCambiando) -> {
            if (!saDuJoErCambiando) {
                saDuJoErRedibujarGris();
            }
        });
        lienzoMapa.setOnMouseClicked(saDuJoErE -> saDuJoErColocarAMano(saDuJoErE.getX(), saDuJoErE.getY()));
        saDuJoErTarjetaCambio();
    }

    // ------------------------------------------------------------------ estado

    private void saDuJoErTarjetaCambio() {
        SaDuJoErInfoTarjeta saDuJoErT = estado.saDuJoErTarjetaProperty().get();
        numeracion = null;
        fotos.clear();
        fotoWebcam = -1;
        resultado = null;
        planAplicado = null;
        lblEstadoCamara.setText(saDuJoErT == null
                ? "Primero busca la tarjeta en el paso 1: la app lee cuántas receptoras hay y de qué tamaño."
                : saDuJoErT.nombre() + ": " + saDuJoErT.saDuJoErTotalReceptoras() + (saDuJoErT.saDuJoErTotalReceptoras() == 1 ? " receptora" : " receptoras")
                + ". Numera, toma la foto y la app arma el mapa sola.");
        List<SaDuJoErPantallaGuardada> saDuJoErCoinciden = saDuJoErT == null ? List.of() : guardadas.saDuJoErCoincidentes(saDuJoErT);
        cbGuardadas.getItems().setAll(saDuJoErCoinciden);
        cbGuardadas.setValue(saDuJoErCoinciden.isEmpty() ? null : saDuJoErCoinciden.get(0));
        boxGuardadas.setVisible(!saDuJoErCoinciden.isEmpty());
        boxGuardadas.setManaged(!saDuJoErCoinciden.isEmpty());
        saDuJoErMostrarResultado();
        saDuJoErBotones();
    }

    private void saDuJoErBotones() {
        SaDuJoErInfoTarjeta saDuJoErT = estado.saDuJoErTarjetaProperty().get();
        boolean saDuJoErNumerado = numeracion != null && respaldoOriginal != null;
        boolean saDuJoErListo = resultado != null && resultado.saDuJoErCompleto();
        btnNumerar.setDisable(ocupado || saDuJoErT == null);
        btnWebcam.setDisable(ocupado || !saDuJoErNumerado);
        btnAbrirFotos.setDisable(ocupado || !saDuJoErNumerado);
        btnDestello.setDisable(ocupado || !saDuJoErNumerado || fotoWebcam < 0 || resultado == null || resultado.faltantes().isEmpty());
        btnSetearMapa.setDisable(ocupado || !saDuJoErListo || (!saDuJoErPlanFinal().probado() && !chkNoProbadoCamara.isSelected()));
        btnGuardarCamara.setDisable(ocupado || planAplicado == null);
        btnGuardarPantalla.setDisable(ocupado || posicionesAplicadas == null);
        btnCancelarCamara.setDisable(ocupado || respaldoOriginal == null);
        btnSetearGuardada.setDisable(ocupado || saDuJoErT == null || cbGuardadas.getValue() == null
                || !chkNoProbadoCamara.isSelected() && !SaDuJoErPantallasGuardadasService.saDuJoErPlan(cbGuardadas.getValue(), saDuJoErT).probado());
        progresoCamara.setVisible(ocupado);
        progresoCamara.setManaged(ocupado);
        saDuJoErResaltarSiguiente(saDuJoErNumerado, saDuJoErListo);
        saDuJoErActualizarCasilla();
    }

    /** Solo el paso que toca ahora va en azul: así se sabe qué pulsar sin leer nada. */
    private void saDuJoErResaltarSiguiente(boolean saDuJoErNumerado, boolean saDuJoErListo) {
        Button saDuJoErSiguiente = planAplicado != null ? btnGuardarCamara
                : saDuJoErListo ? btnSetearMapa
                : saDuJoErNumerado ? btnAbrirFotos
                : btnNumerar;
        for (Button saDuJoErB : List.of(btnNumerar, btnAbrirFotos, btnSetearMapa, btnGuardarCamara)) {
            saDuJoErB.getStyleClass().remove("accent");
            if (saDuJoErB == saDuJoErSiguiente) {
                saDuJoErB.getStyleClass().add("accent");
            }
        }
    }

    /**
     * La casilla «no probado» solo aparece si lo que se va a escribir NO es el caso probado (1 receptora
     * 128×128 en P1). Con tu gabinete único queda oculta, como dice la guía. Al ocultarse se desmarca.
     */
    private void saDuJoErActualizarCasilla() {
        SaDuJoErInfoTarjeta saDuJoErT = estado.saDuJoErTarjetaProperty().get();
        boolean saDuJoErHace = false;
        if (saDuJoErT != null) {
            Screen saDuJoErM = cbMonitorLed.getValue();
            if (saDuJoErM != null) {
                int[] saDuJoErR = SaDuJoErVentanaNumeracion.saDuJoErResolucion(saDuJoErM);
                saDuJoErHace = !SaDuJoErPlanNumeracion.saDuJoErCrear(saDuJoErT, saDuJoErR[0], saDuJoErR[1]).plan().probado();
            }
            if (cbGuardadas.getValue() != null && !SaDuJoErPantallasGuardadasService.saDuJoErPlan(cbGuardadas.getValue(), saDuJoErT).probado()) {
                saDuJoErHace = true;
            }
            if (resultado != null && numeracion != null && resultado.saDuJoErCompleto() && !saDuJoErPlanFinal().probado()) {
                saDuJoErHace = true;
            }
        }
        chkNoProbadoCamara.setVisible(saDuJoErHace);
        chkNoProbadoCamara.setManaged(saDuJoErHace);
        if (!saDuJoErHace && chkNoProbadoCamara.isSelected()) {
            chkNoProbadoCamara.setSelected(false);
        }
    }

    @FXML
    void saDuJoErCerrarVideoLed() {
        LOG.info("[Interfaz] Botón Cerrar video del LED pulsado");
        ventana.saDuJoErCerrar();
        muestraNumeracion = false;
    }

    private SaDuJoErPlanSeteo saDuJoErPlanFinal() {
        SaDuJoErInfoTarjeta saDuJoErT = estado.saDuJoErTarjetaProperty().get();
        if (resultado == null || numeracion == null || saDuJoErT == null) {
            return new SaDuJoErPlanSeteo(List.of(), List.of("Sin mapa."), List.of(), false);
        }
        return SaDuJoErMapaDesdeCeldas.saDuJoErPlan(saDuJoErT, resultado.saDuJoErPosiciones(numeracion.saDuJoErPorMarca()), "Cámara");
    }

    // ------------------------------------------------------------------ 1. numerar

    @FXML
    void saDuJoErNumerar() {
        SaDuJoErInfoTarjeta saDuJoErT = estado.saDuJoErTarjetaProperty().get();
        Screen saDuJoErMonitor = cbMonitorLed.getValue();
        if (saDuJoErT == null || saDuJoErMonitor == null) {
            return;
        }
        int[] saDuJoErRes = SaDuJoErVentanaNumeracion.saDuJoErResolucion(saDuJoErMonitor);
        SaDuJoErNumeracion saDuJoErN = SaDuJoErPlanNumeracion.saDuJoErCrear(saDuJoErT, saDuJoErRes[0], saDuJoErRes[1]);
        LOG.info("[Interfaz] Botón Numerar pulsado ({} receptoras, video {}x{})", saDuJoErT.saDuJoErTotalReceptoras(), saDuJoErRes[0], saDuJoErRes[1]);
        if (!saDuJoErN.saDuJoErSePuede()) {
            notificador.saDuJoErError(String.join(" ", saDuJoErN.errores().isEmpty() ? saDuJoErN.plan().errores() : saDuJoErN.errores()));
            return;
        }
        if (!saDuJoErN.plan().probado() && !chkNoProbadoCamara.isSelected()) {
            LOG.info("[Interfaz] Numerar bloqueado: falta marcar la casilla «no probado» (no se escribió nada)");
            notificador.saDuJoErError("Marca la casilla de configuración no probada para numerar varias receptoras.");
            return;
        }
        String saDuJoErYaNumerado = numeracion != null
                ? "ATENCIÓN: la pantalla YA está numerada. Si continúas se vuelve a escribir en la tarjeta (otra vez"
                + " en RAM, con otro respaldo). Para cambiar solo el gris de las marcas NO hace falta: mueve el"
                + " control.\n\n"
                : "";
        String saDuJoErTexto = saDuJoErYaNumerado + "Mapa TEMPORAL para numerar los gabinetes (solo memoria de trabajo, NO se guarda):\n\n"
                + saDuJoErN.plan().saDuJoErDescribir() + "\n\nAntes se hace un respaldo del estado actual. «3 Setear mapa» reemplaza este"
                + " mapa temporal por el de la foto; «Cancelar y restaurar» vuelve a ese respaldo. No se toca el"
                + " brillo, el firmware ni la configuración de los módulos.";
        if (numeracion != null) {
            LOG.info("[Interfaz] Numerar pulsado con la pantalla ya numerada; el diálogo lo advierte");
        }
        if (!notificador.saDuJoErConfirmar(numeracion != null ? "¿Numerar OTRA VEZ?" : "¿Numerar los gabinetes?", saDuJoErTexto)) {
            LOG.info("[Interfaz] Numerar cancelado por el usuario: no se escribió nada");
            return;
        }
        LOG.info("[Interfaz] Numerar confirmado por el usuario");
        boolean saDuJoErPermitir = chkNoProbadoCamara.isSelected();
        saDuJoErTarea("Numerando…", saDuJoErLog -> tarjetas.saDuJoErSetear(saDuJoErT.puertoSerie(), saDuJoErN.plan(), false, saDuJoErPermitir, saDuJoErLog), saDuJoErR -> {
            if (saDuJoErR.correcto()) {
                if (respaldoOriginal == null) {
                    respaldoOriginal = saDuJoErR.respaldo();
                }
                numeracion = saDuJoErN;
                fotos.clear();
                fotoWebcam = -1;
                resultado = null;
                planAplicado = null;
                posicionesAplicadas = null;
                ventana.saDuJoErMostrar(saDuJoErMonitor, SaDuJoErDibujoPatron.saDuJoErPng(SaDuJoErDibujoPatron.saDuJoErNumeracion(saDuJoErRes[0], saDuJoErRes[1], saDuJoErN.casillas(), saDuJoErGris())));
                muestraNumeracion = true;
                notificador.saDuJoErExito("Gabinetes numerados. Toma la foto con la webcam o con el celular.");
            }
            saDuJoErMostrarResultado();
        });
    }

    /** Vuelve a dibujar la numeración con el gris nuevo. Solo video: ninguna escritura en la tarjeta. */
    private void saDuJoErRedibujarGris() {
        Screen saDuJoErMonitor = cbMonitorLed.getValue();
        if (!muestraNumeracion || numeracion == null || ocupado || saDuJoErMonitor == null || !ventana.saDuJoErEstaAbierta()) {
            return;
        }
        int[] saDuJoErRes = SaDuJoErVentanaNumeracion.saDuJoErResolucion(saDuJoErMonitor);
        ventana.saDuJoErMostrar(saDuJoErMonitor, SaDuJoErDibujoPatron.saDuJoErPng(SaDuJoErDibujoPatron.saDuJoErNumeracion(saDuJoErRes[0], saDuJoErRes[1], numeracion.casillas(), saDuJoErGris())));
        LOG.info("[Interfaz] Gris de las marcas: {} (solo cambia el video del LED; no se escribe en la tarjeta)", saDuJoErGris());
    }

    private int saDuJoErGris() {
        return (int) Math.round(sldGris.getValue());
    }

    // ------------------------------------------------------------------ 2. fotos

    @FXML
    void saDuJoErFotosWebcam() {
        Screen saDuJoErMonitor = cbMonitorLed.getValue();
        int[] saDuJoErRes = SaDuJoErVentanaNumeracion.saDuJoErResolucion(saDuJoErMonitor);
        int saDuJoErCam = cbWebcam.getValue();
        LOG.info("[Interfaz] Botón Fotos con webcam pulsado (cámara {})", saDuJoErCam + 1);
        saDuJoErAnalizarEnFondo("Tomando ráfaga con la cámara " + (saDuJoErCam + 1) + "…", saDuJoErLog -> {
            List<Mat> saDuJoErRafaga = new ArrayList<>();
            try (SaDuJoErCamaraWeb saDuJoErC = new SaDuJoErCamaraWeb(saDuJoErCam)) {
                for (int saDuJoErG : GRISES_RAFAGA) {
                    saDuJoErEnFx(() -> ventana.saDuJoErMostrar(saDuJoErMonitor, SaDuJoErDibujoPatron.saDuJoErPng(SaDuJoErDibujoPatron.saDuJoErNumeracion(saDuJoErRes[0], saDuJoErRes[1],
                            numeracion.casillas(), saDuJoErG))));
                    Thread.sleep(450);
                    saDuJoErRafaga.add(saDuJoErC.saDuJoErFoto());
                    saDuJoErLog.accept("  Foto con marcas en gris " + saDuJoErG);
                }
            } finally {
                saDuJoErEnFx(() -> ventana.saDuJoErMostrar(saDuJoErMonitor, SaDuJoErDibujoPatron.saDuJoErPng(SaDuJoErDibujoPatron.saDuJoErNumeracion(saDuJoErRes[0], saDuJoErRes[1],
                        numeracion.casillas(), saDuJoErGris()))));
            }
            List<SaDuJoErMarca> saDuJoErMarcas = SaDuJoErDetectorMarcas.saDuJoErDetectarRafaga(saDuJoErRafaga);
            saDuJoErLog.accept("  Marcas encontradas: " + saDuJoErMarcas.size() + " de " + numeracion.casillas().size());
            return List.of(saDuJoErMarcas);
        }, true);
    }

    @FXML
    void saDuJoErAbrirFotos() {
        FileChooser saDuJoErFc = new FileChooser();
        saDuJoErFc.setTitle("Fotos de la pantalla numerada (puedes elegir varias)");
        saDuJoErFc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Fotos", "*.jpg", "*.jpeg", "*.png", "*.JPG", "*.PNG"));
        List<File> saDuJoErElegidas = saDuJoErFc.showOpenMultipleDialog(lblEstadoCamara.getScene().getWindow());
        if (saDuJoErElegidas == null || saDuJoErElegidas.isEmpty()) {
            return;
        }
        saDuJoErAnalizarArchivos(saDuJoErElegidas);
    }

    /** Analiza fotos ya elegidas (todas juntas, en cualquier orden). */
    void saDuJoErAnalizarArchivos(List<File> saDuJoErElegidas) {
        LOG.info("[Interfaz] Abrir fotos: {} archivo(s)", saDuJoErElegidas.size());
        List<File> saDuJoErLista = List.copyOf(saDuJoErElegidas);
        saDuJoErAnalizarEnFondo("Analizando " + saDuJoErLista.size() + (saDuJoErLista.size() == 1 ? " foto…" : " fotos…"), saDuJoErLog -> {
            List<List<SaDuJoErMarca>> saDuJoErTodas = new ArrayList<>();
            for (File saDuJoErF : saDuJoErLista) {
                List<SaDuJoErMarca> saDuJoErMarcas = SaDuJoErDetectorMarcas.saDuJoErDetectar(SaDuJoErDetectorMarcas.saDuJoErLeer(saDuJoErF.toPath()));
                saDuJoErLog.accept("  " + saDuJoErF.getName() + ": " + saDuJoErDescribirMarcas(saDuJoErMarcas, numeracion.saDuJoErPorMarca().keySet()));
                saDuJoErTodas.add(saDuJoErMarcas);
            }
            return saDuJoErTodas;
        }, false);
    }

    /** Detecta en segundo plano, suma las fotos y vuelve a analizar todas juntas. */
    private void saDuJoErAnalizarEnFondo(String saDuJoErTitulo, SaDuJoErFuncionLog<List<List<SaDuJoErMarca>>> saDuJoErDeteccion, boolean saDuJoErEsWebcam) {
        saDuJoErEjecutar(saDuJoErTitulo, saDuJoErLog -> {
            long saDuJoErT0 = System.nanoTime();
            List<List<SaDuJoErMarca>> saDuJoErNuevas = saDuJoErDeteccion.saDuJoErAplicar(saDuJoErLog);
            fotos.addAll(saDuJoErNuevas);
            if (saDuJoErEsWebcam) {
                fotoWebcam = fotos.size() - 1;
            }
            SaDuJoErResultado saDuJoErR = SaDuJoErAnalizadorFotos.saDuJoErAnalizar(new ArrayList<>(fotos), numeracion.saDuJoErPorMarca());
            saDuJoErLog.accept(String.format("  Análisis de %d foto(s): %d ms", fotos.size(), (System.nanoTime() - saDuJoErT0) / 1_000_000));
            return saDuJoErR;
        }, saDuJoErR -> {
            resultado = saDuJoErR;
            saDuJoErRegistrarResultado(saDuJoErR, numeracion.saDuJoErPorMarca());
            saDuJoErMostrarResultado();
        });
    }

    @FXML
    void saDuJoErLimpiarFotos() {
        LOG.info("[Interfaz] Botón Limpiar fotos pulsado: se quitaron {} foto(s) (no escribe en la tarjeta)", fotos.size());
        fotos.clear();
        fotoWebcam = -1;
        resultado = null;
        saDuJoErMostrarResultado();
        saDuJoErBotones();
    }

    // ------------------------------------------------------------------ 3. faltantes

    @FXML
    void saDuJoErBuscarConDestello() {
        Screen saDuJoErMonitor = cbMonitorLed.getValue();
        int[] saDuJoErRes = SaDuJoErVentanaNumeracion.saDuJoErResolucion(saDuJoErMonitor);
        int saDuJoErCam = cbWebcam.getValue();
        List<Integer> saDuJoErFaltan = new ArrayList<>(resultado.faltantes());
        LOG.info("[Interfaz] Botón Destello pulsado: {} faltantes", saDuJoErFaltan.size());
        saDuJoErEjecutar("Modo destello (" + saDuJoErFaltan.size() + " gabinetes)…", saDuJoErLog -> {
            SaDuJoErResultado saDuJoErR = resultado;
            Map<Integer, SaDuJoErCasilla> saDuJoErCasillas = numeracion.saDuJoErPorMarca();
            try (SaDuJoErCamaraWeb saDuJoErC = new SaDuJoErCamaraWeb(saDuJoErCam)) {
                saDuJoErEnFx(() -> ventana.saDuJoErMostrar(saDuJoErMonitor, SaDuJoErDibujoPatron.saDuJoErPng(SaDuJoErDibujoPatron.saDuJoErDestello(saDuJoErRes[0], saDuJoErRes[1], null, 255))));
                Thread.sleep(450);
                Mat saDuJoErNegro = saDuJoErC.saDuJoErFoto();
                for (int saDuJoErId : saDuJoErFaltan) {
                    SaDuJoErCasilla saDuJoErK = saDuJoErCasillas.get(saDuJoErId);
                    saDuJoErEnFx(() -> ventana.saDuJoErMostrar(saDuJoErMonitor, SaDuJoErDibujoPatron.saDuJoErPng(SaDuJoErDibujoPatron.saDuJoErDestello(saDuJoErRes[0], saDuJoErRes[1], saDuJoErK, 255))));
                    Thread.sleep(450);
                    Point saDuJoErP = SaDuJoErDestello.saDuJoErUbicar(saDuJoErNegro, saDuJoErC.saDuJoErFoto());
                    int[] saDuJoErCelda = saDuJoErP == null ? null : SaDuJoErAnalizadorFotos.saDuJoErCeldaDeDestello(saDuJoErR, fotoWebcam, saDuJoErP);
                    if (saDuJoErCelda == null) {
                        saDuJoErLog.accept("  " + saDuJoErK.saDuJoErEtiqueta() + ": no se vio el destello. Colócalo a mano.");
                    } else {
                        saDuJoErR = saDuJoErR.saDuJoErConCelda(saDuJoErId, saDuJoErCelda[0], saDuJoErCelda[1]);
                        saDuJoErLog.accept("  " + saDuJoErK.saDuJoErEtiqueta() + ": encontrado.");
                    }
                }
            } finally {
                saDuJoErEnFx(() -> ventana.saDuJoErMostrar(saDuJoErMonitor, SaDuJoErDibujoPatron.saDuJoErPng(SaDuJoErDibujoPatron.saDuJoErNumeracion(saDuJoErRes[0], saDuJoErRes[1],
                        numeracion.casillas(), saDuJoErGris()))));
            }
            return saDuJoErR;
        }, saDuJoErR -> {
            resultado = saDuJoErR;
            saDuJoErMostrarResultado();
        });
    }

    /** Clic en el dibujo: coloca el gabinete faltante elegido en esa celda. */
    private void saDuJoErColocarAMano(double saDuJoErX, double saDuJoErY) {
        Integer saDuJoErId = cbFaltantes.getValue();
        if (resultado == null || saDuJoErId == null || ocupado) {
            return;
        }
        double[] saDuJoErG = saDuJoErGeometriaLienzo();
        int saDuJoErCol = (int) Math.floor((saDuJoErX - saDuJoErG[0]) / saDuJoErG[2]) - 1;
        int saDuJoErFila = (int) Math.floor((saDuJoErY - saDuJoErG[1]) / saDuJoErG[2]) - 1;
        LOG.info("[Interfaz] Gabinete {} colocado a mano en {},{}", saDuJoErId, saDuJoErCol, saDuJoErFila);
        resultado = resultado.saDuJoErConCelda(saDuJoErId, saDuJoErCol, saDuJoErFila);
        saDuJoErMostrarResultado();
    }

    // ------------------------------------------------------------------ 4/5. setear y guardar

    @FXML
    void saDuJoErSetearMapa() {
        SaDuJoErInfoTarjeta saDuJoErT = estado.saDuJoErTarjetaProperty().get();
        SaDuJoErPlanSeteo saDuJoErPlan = saDuJoErPlanFinal();
        if (saDuJoErT == null || !saDuJoErPlan.saDuJoErSePuedeSetear()) {
            notificador.saDuJoErError(String.join(" ", saDuJoErPlan.errores()));
            return;
        }
        Map<String, int[]> saDuJoErPos = resultado.saDuJoErPosiciones(numeracion.saDuJoErPorMarca());
        saDuJoErAplicar(saDuJoErT, saDuJoErPlan, saDuJoErPos, numeracion.casillas());
    }

    @FXML
    void saDuJoErSetearGuardada() {
        SaDuJoErInfoTarjeta saDuJoErT = estado.saDuJoErTarjetaProperty().get();
        SaDuJoErPantallaGuardada saDuJoErP = cbGuardadas.getValue();
        if (saDuJoErT == null || saDuJoErP == null) {
            return;
        }
        SaDuJoErPlanSeteo saDuJoErPlan = SaDuJoErPantallasGuardadasService.saDuJoErPlan(saDuJoErP, saDuJoErT);
        if (!saDuJoErPlan.saDuJoErSePuedeSetear()) {
            notificador.saDuJoErError(String.join(" ", saDuJoErPlan.errores()));
            return;
        }
        LOG.info("[Interfaz] Setear pantalla guardada «{}»", saDuJoErP.getNombre());
        Screen saDuJoErMonitor = cbMonitorLed.getValue();
        int[] saDuJoErRes = SaDuJoErVentanaNumeracion.saDuJoErResolucion(saDuJoErMonitor);
        // casillas solo para el dibujo de comprobacion (tamano y numero de cada receptora)
        SaDuJoErNumeracion saDuJoErN = SaDuJoErPlanNumeracion.saDuJoErCrear(saDuJoErT, Math.max(saDuJoErRes[0], 4096), Math.max(saDuJoErRes[1], 4096));
        // «usada» solo cambia si el seteo se confirmó y salió bien (antes cambiaba aunque se cancelara)
        saDuJoErAplicar(saDuJoErT, saDuJoErPlan, SaDuJoErPantallasGuardadasService.saDuJoErTextoAMapa(saDuJoErP.getMapa()), saDuJoErN.casillas(), () -> guardadas.saDuJoErMarcarUsada(saDuJoErP));
    }

    private void saDuJoErAplicar(SaDuJoErInfoTarjeta saDuJoErT, SaDuJoErPlanSeteo saDuJoErPlan, Map<String, int[]> saDuJoErPos, List<SaDuJoErCasilla> saDuJoErCasillas) {
        saDuJoErAplicar(saDuJoErT, saDuJoErPlan, saDuJoErPos, saDuJoErCasillas, () -> { });
    }

    private void saDuJoErAplicar(SaDuJoErInfoTarjeta saDuJoErT, SaDuJoErPlanSeteo saDuJoErPlan, Map<String, int[]> saDuJoErPos, List<SaDuJoErCasilla> saDuJoErCasillas,
                         Runnable saDuJoErSiSaleBien) {
        String saDuJoErTexto = "Se escribirá en " + saDuJoErT.nombre() + " (" + saDuJoErT.puertoSerie() + ") el mapa detectado:\n\n"
                + saDuJoErPlan.saDuJoErDescribir() + "\n\nSolo memoria de trabajo: todavía NO se guarda. Después mira el LED: cada"
                + " gabinete debe mostrar su número derecho y los bordes deben formar una cuadrícula continua.";
        LOG.info("[Interfaz] Botón Setear mapa pulsado; se muestra la confirmación");
        if (!notificador.saDuJoErConfirmar("¿Setear el mapa?", saDuJoErTexto)) {
            LOG.info("[Interfaz] Setear mapa cancelado por el usuario: no se escribió nada");
            return;
        }
        LOG.info("[Interfaz] Setear mapa confirmado por el usuario");
        Screen saDuJoErMonitor = cbMonitorLed.getValue();
        int[] saDuJoErRes = SaDuJoErVentanaNumeracion.saDuJoErResolucion(saDuJoErMonitor);
        boolean saDuJoErPermitir = chkNoProbadoCamara.isSelected();
        saDuJoErTarea("Seteando el mapa…", saDuJoErLog -> tarjetas.saDuJoErSetear(saDuJoErT.puertoSerie(), saDuJoErPlan, false, saDuJoErPermitir, saDuJoErLog), saDuJoErR -> {
            if (saDuJoErR.correcto()) {
                if (respaldoOriginal == null) {
                    respaldoOriginal = saDuJoErR.respaldo();
                }
                planAplicado = saDuJoErPlan;
                respaldoAplicado = saDuJoErR.respaldo();
                posicionesAplicadas = saDuJoErPos;
                ventana.saDuJoErMostrar(saDuJoErMonitor, SaDuJoErDibujoPatron.saDuJoErPng(SaDuJoErDibujoPatron.saDuJoErComprobacion(saDuJoErRes[0], saDuJoErRes[1], saDuJoErCasillas, saDuJoErPos, 200)));
                muestraNumeracion = false;
                saDuJoErSiSaleBien.run();
                notificador.saDuJoErExito("Mapa aplicado. Mira el LED y, si se ve bien, pulsa Guardar en la tarjeta.");
            }
        });
    }

    @FXML
    void saDuJoErGuardarTarjeta() {
        SaDuJoErInfoTarjeta saDuJoErT = estado.saDuJoErTarjetaProperty().get();
        if (saDuJoErT == null || planAplicado == null) {
            return;
        }
        LOG.info("[Interfaz] Botón Guardar en la tarjeta (cámara) pulsado; se muestra la confirmación");
        if (!notificador.saDuJoErConfirmar("¿Guardar en la tarjeta?", "Se guardará en la emisora y en las receptoras:\n\n"
                + planAplicado.saDuJoErDescribir() + "\n\nGuarda solo si ya viste en el LED que todo está en su lugar. La"
                + " emisora puede tardar (se espera hasta 5 s); si no confirma, NO se repite.")) {
            LOG.info("[Interfaz] Guardar (cámara) cancelado por el usuario");
            return;
        }
        LOG.info("[Interfaz] Guardar (cámara) confirmado por el usuario");
        SaDuJoErPlanSeteo saDuJoErP = planAplicado;
        saDuJoErTarea("Guardando…", saDuJoErLog -> tarjetas.saDuJoErGuardar(saDuJoErT.puertoSerie(), saDuJoErP, respaldoAplicado, saDuJoErLog), saDuJoErR -> {
            if (saDuJoErR.correcto()) {
                planAplicado = null;
                respaldoOriginal = null;     // lo guardado es ahora el estado bueno
                notificador.saDuJoErExito("Guardado. Ponle un nombre con «Recordar pantalla» para setearla rápido la próxima vez.");
            }
        });
    }

    @FXML
    void saDuJoErGuardarPantalla() {
        SaDuJoErInfoTarjeta saDuJoErT = estado.saDuJoErTarjetaProperty().get();
        if (saDuJoErT == null || posicionesAplicadas == null) {
            return;
        }
        TextInputDialog saDuJoErD = new TextInputDialog("Pantalla " + saDuJoErT.saDuJoErTotalReceptoras() + " gabinetes");
        saDuJoErD.initOwner(lblEstadoCamara.getScene().getWindow());   // si no, puede quedar detrás de la principal
        saDuJoErD.setTitle("Recordar pantalla");
        saDuJoErD.setHeaderText("Nombre para esta pantalla (por ejemplo, Escenario Plaza Norte)");
        LOG.info("[Interfaz] Botón Recordar pantalla pulsado; se pide el nombre");
        saDuJoErD.showAndWait().ifPresentOrElse(saDuJoErNombre -> {
            try {
                SaDuJoErPantallaGuardada saDuJoErP = guardadas.saDuJoErGuardar(saDuJoErNombre, saDuJoErT, posicionesAplicadas);
                LOG.info("[Interfaz] Pantalla recordada «{}»", saDuJoErP.getNombre());
                notificador.saDuJoErExito("Pantalla «" + saDuJoErP.getNombre() + "» guardada en la app.");
                saDuJoErTarjetaCambioConservando();
            } catch (RuntimeException saDuJoErE) {
                LOG.warn("[Interfaz] Recordar pantalla falló: {}", saDuJoErMensajeDeError(saDuJoErE), saDuJoErE);
                notificador.saDuJoErError(saDuJoErMensajeDeError(saDuJoErE));
            }
        }, () -> LOG.info("[Interfaz] Recordar pantalla cancelado: no se guardó nada"));
    }

    private void saDuJoErTarjetaCambioConservando() {
        SaDuJoErInfoTarjeta saDuJoErT = estado.saDuJoErTarjetaProperty().get();
        List<SaDuJoErPantallaGuardada> saDuJoErCoinciden = saDuJoErT == null ? List.of() : guardadas.saDuJoErCoincidentes(saDuJoErT);
        cbGuardadas.getItems().setAll(saDuJoErCoinciden);
        cbGuardadas.setValue(saDuJoErCoinciden.isEmpty() ? null : saDuJoErCoinciden.get(0));
        boxGuardadas.setVisible(!saDuJoErCoinciden.isEmpty());
        boxGuardadas.setManaged(!saDuJoErCoinciden.isEmpty());
        saDuJoErBotones();
    }

    @FXML
    void saDuJoErCancelarYRestaurar() {
        SaDuJoErInfoTarjeta saDuJoErT = estado.saDuJoErTarjetaProperty().get();
        if (saDuJoErT == null || respaldoOriginal == null) {
            return;
        }
        if (!notificador.saDuJoErConfirmar("¿Cancelar y volver a como estaba?", "Se vuelve a escribir en RAM el respaldo "
                + respaldoOriginal.getFileName() + " (el estado de antes de numerar). No se guarda nada.")) {
            return;
        }
        LOG.info("[Interfaz] Cancelar cámara y restaurar {}", respaldoOriginal.getFileName());
        Path saDuJoErArchivo = respaldoOriginal;
        saDuJoErTarea("Restaurando…", saDuJoErLog -> tarjetas.saDuJoErRestaurar(saDuJoErT.puertoSerie(), saDuJoErArchivo, false, saDuJoErLog), saDuJoErR -> {
            if (saDuJoErR.correcto()) {
                ventana.saDuJoErCerrar();
                muestraNumeracion = false;
                respaldoOriginal = null;
                numeracion = null;
                fotos.clear();
                resultado = null;
                planAplicado = null;
                posicionesAplicadas = null;
                saDuJoErMostrarResultado();
            }
        });
    }

    // ------------------------------------------------------------------ dibujo del mapa detectado

    private void saDuJoErMostrarResultado() {
        boxAvisosCamara.getChildren().clear();
        GraphicsContext saDuJoErG = lienzoMapa.getGraphicsContext2D();
        saDuJoErG.setFill(Color.web("#11151c"));
        saDuJoErG.fillRect(0, 0, lienzoMapa.getWidth(), lienzoMapa.getHeight());
        cbFaltantes.getItems().clear();
        // El dibujo del mapa solo ocupa lugar cuando hay un resultado que mostrar.
        lienzoMapa.setVisible(resultado != null);
        lienzoMapa.setManaged(resultado != null);
        if (resultado == null) {
            lblResultado.setText(numeracion == null ? "" : "Numerados. Ahora toma la foto y ábrela.");
            saDuJoErBotones();
            return;
        }
        Map<Integer, SaDuJoErCasilla> saDuJoErCas = numeracion.saDuJoErPorMarca();
        List<Integer> saDuJoErSinLugar = resultado.sinEnlace();
        String saDuJoErEstadoMapa;
        if (!resultado.faltantes().isEmpty()) {
            saDuJoErEstadoMapa = ". Faltan " + resultado.faltantes().size() + ": elige uno abajo y haz clic en su lugar.";
        } else if (!saDuJoErSinLugar.isEmpty()) {
            saDuJoErEstadoMapa = ", pero no sé dónde van " + saDuJoErSinLugar.size()
                    + " (punteados). Saca una foto de frente con todos juntos, o colócalos a mano.";
        } else {
            saDuJoErEstadoMapa = resultado.errores().isEmpty() ? ". Pulsa 3 Setear mapa." : ".";
        }
        lblResultado.setText((saDuJoErSinLugar.isEmpty() ? "Ubicados " : "Vistos ") + resultado.celdas().size() + " de "
                + saDuJoErCas.size() + saDuJoErEstadoMapa);
        resultado.errores().forEach(saDuJoErE -> boxAvisosCamara.getChildren().add(SaDuJoErConexionTarjetaController.saDuJoErAlerta(saDuJoErE, false)));
        resultado.avisos().forEach(saDuJoErA -> boxAvisosCamara.getChildren().add(SaDuJoErConexionTarjetaController.saDuJoErAviso(saDuJoErA)));
        if (resultado.saDuJoErCompleto()) {
            SaDuJoErPlanSeteo saDuJoErPlan = saDuJoErPlanFinal();
            saDuJoErPlan.errores().forEach(saDuJoErE -> boxAvisosCamara.getChildren().add(SaDuJoErConexionTarjetaController.saDuJoErAlerta(saDuJoErE, false)));
            if (saDuJoErPlan.saDuJoErSePuedeSetear()) {
                LOG.info("[Cámara] Mapa completo: {}", saDuJoErPlan.saDuJoErResumen());
            }
        }
        // A mano se colocan los que faltan y los que se vieron sin saber dónde van
        List<Integer> saDuJoErAColocar = new ArrayList<>(resultado.faltantes());
        saDuJoErAColocar.addAll(saDuJoErSinLugar);
        cbFaltantes.getItems().setAll(saDuJoErAColocar);
        if (!saDuJoErAColocar.isEmpty()) {
            cbFaltantes.setValue(saDuJoErAColocar.get(0));
        }
        double[] saDuJoErGeo = saDuJoErGeometriaLienzo();
        double saDuJoErOx = saDuJoErGeo[0];
        double saDuJoErOy = saDuJoErGeo[1];
        double saDuJoErLado = saDuJoErGeo[2];
        saDuJoErG.setTextAlign(TextAlignment.CENTER);
        saDuJoErG.setFont(Font.font(Math.max(8, saDuJoErLado / 5)));
        resultado.celdas().forEach((saDuJoErId, saDuJoErC) -> {
            SaDuJoErCasilla saDuJoErK = saDuJoErCas.get(saDuJoErId);
            double saDuJoErX = saDuJoErOx + (saDuJoErC[0] + 1) * saDuJoErLado;
            double saDuJoErY = saDuJoErOy + (saDuJoErC[1] + 1) * saDuJoErLado;
            Color saDuJoErCol = saDuJoErK.puerto() % 2 == 0 ? Color.web("#f0a020") : Color.web("#e04848");
            boolean saDuJoErProvisorio = saDuJoErSinLugar.contains(saDuJoErId);
            saDuJoErG.setFill(saDuJoErCol.deriveColor(0, 1, saDuJoErProvisorio ? 0.15 : 0.35, 1));
            saDuJoErG.fillRect(saDuJoErX + 1, saDuJoErY + 1, saDuJoErLado - 2, saDuJoErLado - 2);
            saDuJoErG.setStroke(saDuJoErCol);
            saDuJoErG.setLineDashes(saDuJoErProvisorio ? new double[]{6, 6} : null);
            saDuJoErG.strokeRect(saDuJoErX + 1, saDuJoErY + 1, saDuJoErLado - 2, saDuJoErLado - 2);
            saDuJoErG.setLineDashes(null);
            saDuJoErG.setFill(Color.WHITE);
            saDuJoErG.fillText(String.format("P:%02d", saDuJoErK.puerto() + 1), saDuJoErX + saDuJoErLado / 2, saDuJoErY + saDuJoErLado * 0.42);
            saDuJoErG.fillText(String.format("#%03d", saDuJoErK.indice() + 1), saDuJoErX + saDuJoErLado / 2, saDuJoErY + saDuJoErLado * 0.72);
        });
        saDuJoErBotones();
    }

    /** {origenX, origenY, lado de celda}: el mapa se dibuja con una celda libre alrededor para colocar a mano. */
    private double[] saDuJoErGeometriaLienzo() {
        int saDuJoErCols = 3;
        int saDuJoErFilas = 3;
        if (resultado != null && !resultado.celdas().isEmpty()) {
            saDuJoErCols = resultado.celdas().values().stream().mapToInt(saDuJoErC -> saDuJoErC[0]).max().orElse(0) + 3;
            saDuJoErFilas = resultado.celdas().values().stream().mapToInt(saDuJoErC -> saDuJoErC[1]).max().orElse(0) + 3;
        }
        double saDuJoErLado = Math.min(lienzoMapa.getWidth() / saDuJoErCols, lienzoMapa.getHeight() / saDuJoErFilas);
        double saDuJoErOx = (lienzoMapa.getWidth() - saDuJoErLado * saDuJoErCols) / 2;
        double saDuJoErOy = (lienzoMapa.getHeight() - saDuJoErLado * saDuJoErFilas) / 2;
        return new double[]{saDuJoErOx, saDuJoErOy, saDuJoErLado};
    }

    // ------------------------------------------------------------------ utilidades

    private void saDuJoErCargarMonitores() {
        List<Screen> saDuJoErMonitores = Screen.getScreens();
        cbMonitorLed.getItems().setAll(saDuJoErMonitores);
        // Windows numera los monitores a su manera; aquí se nombran por su lugar y tamaño, y «Identificar»
        // muestra el número en cada uno (Prueba 8: Windows decía «Monitor 3» y la app «Monitor 2»).
        cbMonitorLed.setConverter(saDuJoErConvertidor(saDuJoErS -> {
            int[] saDuJoErR = SaDuJoErVentanaNumeracion.saDuJoErResolucion(saDuJoErS);
            return "Monitor " + (cbMonitorLed.getItems().indexOf(saDuJoErS) + 1) + " · " + saDuJoErR[0] + "×" + saDuJoErR[1] + " · "
                    + saDuJoErLugarMonitor(saDuJoErS);
        }));
        cbMonitorLed.setValue(saDuJoErMonitores.stream().filter(saDuJoErS -> !saDuJoErS.equals(Screen.getPrimary())).findFirst()
                .orElse(Screen.getPrimary()));
    }

    /** «principal», «a la derecha», «a la izquierda», «arriba» o «abajo» de la principal. */
    static String saDuJoErLugarMonitor(Screen saDuJoErS) {
        Screen saDuJoErP = Screen.getPrimary();
        if (saDuJoErS.equals(saDuJoErP)) {
            return "principal";
        }
        javafx.geometry.Rectangle2D saDuJoErA = saDuJoErS.getBounds();
        javafx.geometry.Rectangle2D saDuJoErB = saDuJoErP.getBounds();
        double saDuJoErDx = saDuJoErA.getMinX() + saDuJoErA.getWidth() / 2 - (saDuJoErB.getMinX() + saDuJoErB.getWidth() / 2);
        double saDuJoErDy = saDuJoErA.getMinY() + saDuJoErA.getHeight() / 2 - (saDuJoErB.getMinY() + saDuJoErB.getHeight() / 2);
        if (Math.abs(saDuJoErDx) >= Math.abs(saDuJoErDy)) {
            return saDuJoErDx > 0 ? "a la derecha" : "a la izquierda";
        }
        return saDuJoErDy > 0 ? "abajo" : "arriba";
    }

    /** Muestra 3 segundos un número grande en cada monitor. No escribe en la tarjeta. */
    @FXML
    void saDuJoErIdentificarMonitores() {
        LOG.info("[Interfaz] Botón Identificar monitores pulsado (no escribe en la tarjeta)");
        List<Screen> saDuJoErPantallas = cbMonitorLed.getItems();
        for (int saDuJoErI = 0; saDuJoErI < saDuJoErPantallas.size(); saDuJoErI++) {
            Screen saDuJoErSc = saDuJoErPantallas.get(saDuJoErI);
            javafx.geometry.Rectangle2D saDuJoErB = saDuJoErSc.getBounds();
            javafx.scene.control.Label saDuJoErN = new javafx.scene.control.Label(String.valueOf(saDuJoErI + 1));
            saDuJoErN.setStyle("-fx-font-size: 160px; -fx-font-weight: bold; -fx-text-fill: white;"
                    + " -fx-background-color: #2f9bff; -fx-padding: 10 60 10 60; -fx-background-radius: 24;");
            javafx.stage.Stage saDuJoErSt = new javafx.stage.Stage(javafx.stage.StageStyle.TRANSPARENT);
            javafx.scene.Scene saDuJoErEsc = new javafx.scene.Scene(new javafx.scene.layout.StackPane(saDuJoErN));
            saDuJoErEsc.setFill(Color.TRANSPARENT);
            ((javafx.scene.layout.StackPane) saDuJoErEsc.getRoot()).setStyle("-fx-background-color: transparent;");
            saDuJoErSt.setScene(saDuJoErEsc);
            saDuJoErSt.setAlwaysOnTop(true);
            saDuJoErSt.setX(saDuJoErB.getMinX() + saDuJoErB.getWidth() / 2 - 150);
            saDuJoErSt.setY(saDuJoErB.getMinY() + saDuJoErB.getHeight() / 2 - 150);
            saDuJoErSt.show();
            javafx.animation.PauseTransition saDuJoErP = new javafx.animation.PauseTransition(javafx.util.Duration.seconds(3));
            saDuJoErP.setOnFinished(saDuJoErE -> saDuJoErSt.close());
            saDuJoErP.play();
        }
    }

    private static <T> StringConverter<T> saDuJoErConvertidor(Function<T, String> saDuJoErF) {
        return new StringConverter<>() {
            @Override
            public String toString(T saDuJoErT) {
                return saDuJoErT == null ? "" : saDuJoErF.apply(saDuJoErT);
            }

            @Override
            public T fromString(String saDuJoErS) {
                return null;
            }
        };
    }

    @FunctionalInterface
    private interface SaDuJoErFuncionLog<T> {
        T saDuJoErAplicar(Consumer<String> saDuJoErLog) throws Exception;
    }

    private static void saDuJoErEnFx(Runnable saDuJoErR) throws InterruptedException {
        java.util.concurrent.CountDownLatch saDuJoErHecho = new java.util.concurrent.CountDownLatch(1);
        Platform.runLater(() -> {
            try {
                saDuJoErR.run();
            } finally {
                saDuJoErHecho.countDown();
            }
        });
        saDuJoErHecho.await();
    }

    /** Operacion con la tarjeta (mismo hilo y registro que el resto de la app). */
    private void saDuJoErTarea(String saDuJoErTitulo, Function<Consumer<String>, SaDuJoErResultadoSeteo> saDuJoErTrabajo, Consumer<SaDuJoErResultadoSeteo> saDuJoErFin) {
        saDuJoErEjecutar(saDuJoErTitulo, saDuJoErTrabajo::apply, saDuJoErR -> {
            LOG.info("[Interfaz] {} terminó: {} - {}", saDuJoErTitulo, saDuJoErR.correcto() ? "CORRECTO" : "NO CORRECTO", saDuJoErR.mensaje());
            txtRegistroCamara.appendText((saDuJoErR.correcto() ? "✔ " : "✖ ") + saDuJoErR.mensaje() + "\n");
            if (!saDuJoErR.correcto()) {
                notificador.saDuJoErError(saDuJoErR.mensaje());
            }
            saDuJoErFin.accept(saDuJoErR);
        }, false);
    }

    /** Copia cada mensaje al panel y, si {@code registrar}, también a led-setup.log como «[Cámara] …». */
    static Consumer<String> saDuJoErConsumidorConRegistro(Consumer<String> saDuJoErPanel, boolean saDuJoErRegistrar) {
        return saDuJoErM -> {
            if (saDuJoErRegistrar && saDuJoErM != null && !saDuJoErM.isBlank()) {
                LOG.info("[Cámara] {}", saDuJoErM.strip());
            }
            saDuJoErPanel.accept(saDuJoErM);
        };
    }

    /**
     * «1 marcas» o, si la foto trae marcas que no son de esta numeración (reflejos, otra pantalla, ruido que
     * parece una marca), «25 marcas (24 de esta pantalla; ignoradas: 190)». Las ajenas no se usan en el mapa.
     */
    static String saDuJoErDescribirMarcas(List<SaDuJoErMarca> saDuJoErMarcas, java.util.Set<Integer> saDuJoErIdsNumeracion) {
        SaDuJoErAnalizadorFotos.SaDuJoErFiltrado saDuJoErF = SaDuJoErAnalizadorFotos.saDuJoErFiltrar(saDuJoErMarcas, saDuJoErIdsNumeracion);
        List<Integer> saDuJoErDeforma = saDuJoErDescartadas(saDuJoErF, SaDuJoErAnalizadorFotos.SaDuJoErDescarte.FORMA);
        List<Integer> saDuJoErPequenas = saDuJoErDescartadas(saDuJoErF, SaDuJoErAnalizadorFotos.SaDuJoErDescarte.PEQUENA);
        List<Integer> saDuJoErEncima = saDuJoErDescartadas(saDuJoErF, SaDuJoErAnalizadorFotos.SaDuJoErDescarte.ENCIMA);
        List<Integer> saDuJoErAjenas = saDuJoErF.usadas().stream().map(SaDuJoErMarca::id).filter(saDuJoErId -> !saDuJoErIdsNumeracion.contains(saDuJoErId))
                .sorted().toList();
        if (saDuJoErAjenas.isEmpty() && saDuJoErF.descartadas().isEmpty()) {
            return saDuJoErMarcas.size() + " marcas";
        }
        int saDuJoErBuenas = saDuJoErF.usadas().size() - saDuJoErAjenas.size();
        StringBuilder saDuJoErSb = new StringBuilder(saDuJoErMarcas.size() + " marcas (" + saDuJoErBuenas + " de esta pantalla");
        if (!saDuJoErDeforma.isEmpty()) {
            saDuJoErSb.append("; descartadas por forma deformada: ").append(saDuJoErUnir(saDuJoErDeforma));
        }
        if (!saDuJoErPequenas.isEmpty()) {
            saDuJoErSb.append("; descartadas por diminutas: ").append(saDuJoErUnir(saDuJoErPequenas));
        }
        if (!saDuJoErEncima.isEmpty()) {
            saDuJoErSb.append("; descartadas por estar encima de otra: ").append(saDuJoErUnir(saDuJoErEncima));
        }
        if (!saDuJoErAjenas.isEmpty()) {
            saDuJoErSb.append("; ignoradas: ").append(saDuJoErUnir(saDuJoErAjenas));
        }
        // Marcas de esta pantalla de buen tamaño que no se usaron (de costado o pisadas): avisar. La basura
        // diminuta que por casualidad tiene una id de la pantalla no merece aviso.
        double saDuJoErMayor = saDuJoErMarcas.stream().mapToDouble(SaDuJoErMarca::saDuJoErLado).max().orElse(0);
        List<Integer> saDuJoErPropiasPerdidas = saDuJoErF.descartadas().stream()
                .filter(saDuJoErD -> saDuJoErIdsNumeracion.contains(saDuJoErD.marca().id()))
                .filter(saDuJoErD -> saDuJoErD.marca().saDuJoErLado() >= SaDuJoErAnalizadorFotos.TAMANO_MINIMO_RELATIVO * saDuJoErMayor)
                .map(saDuJoErD -> saDuJoErD.marca().id()).sorted().toList();
        if (!saDuJoErPropiasPerdidas.isEmpty()) {
            saDuJoErSb.append("; ATENCIÓN: no se usaron marcas de esta pantalla (").append(saDuJoErUnir(saDuJoErPropiasPerdidas))
                    .append("): saca la foto más de frente");
        }
        return saDuJoErSb.append(")").toString();
    }

    private static List<Integer> saDuJoErDescartadas(SaDuJoErAnalizadorFotos.SaDuJoErFiltrado saDuJoErF, SaDuJoErAnalizadorFotos.SaDuJoErDescarte saDuJoErMotivo) {
        return saDuJoErF.descartadas().stream().filter(saDuJoErD -> saDuJoErD.motivo() == saDuJoErMotivo).map(saDuJoErD -> saDuJoErD.marca().id()).sorted().toList();
    }

    private static String saDuJoErUnir(List<Integer> saDuJoErIds) {
        return saDuJoErIds.stream().map(String::valueOf).collect(java.util.stream.Collectors.joining(", "));
    }

    /** Texto de un error para el panel y el registro; nunca vacío (antes salía «null» o «Error»). */
    static String saDuJoErMensajeDeError(Throwable saDuJoErEx) {
        if (saDuJoErEx == null) {
            return "Error desconocido";
        }
        String saDuJoErM = saDuJoErEx.getMessage();
        return saDuJoErM == null || saDuJoErM.isBlank() ? saDuJoErEx.getClass().getSimpleName() : saDuJoErM;
    }

    /**
     * Deja en led-setup.log el resultado completo del análisis: el resumen, cada error, cada aviso y qué
     * gabinetes faltan (antes solo quedaba el resumen y los errores solo se veían en el panel).
     */
    static void saDuJoErRegistrarResultado(SaDuJoErResultado saDuJoErR, Map<Integer, SaDuJoErCasilla> saDuJoErPorMarca) {
        if (saDuJoErR.sinEnlace().isEmpty()) {
            LOG.info("[Interfaz] Análisis: {} ubicadas, {} faltantes, {} errores", saDuJoErR.celdas().size(),
                    saDuJoErR.faltantes().size(), saDuJoErR.errores().size());
        } else {
            // «4 ubicadas, 3 sin posición segura» se leía como si las 4 estuvieran bien (Prueba 9, L1557)
            LOG.info("[Interfaz] Análisis: {} vistas ({} con posición segura, {} sin posición segura), {} faltantes,"
                            + " {} errores", saDuJoErR.celdas().size(), saDuJoErR.celdas().size() - saDuJoErR.sinEnlace().size(),
                    saDuJoErR.sinEnlace().size(), saDuJoErR.faltantes().size(), saDuJoErR.errores().size());
        }
        for (String saDuJoErE : saDuJoErR.errores()) {
            LOG.warn("[Cámara] Error de análisis: {}", saDuJoErE);
        }
        for (String saDuJoErA : saDuJoErR.avisos()) {
            LOG.info("[Cámara] Aviso de análisis: {}", saDuJoErA);
        }
        if (!saDuJoErR.sinEnlace().isEmpty()) {
            List<String> saDuJoErNombres = new ArrayList<>();
            for (Integer saDuJoErId : saDuJoErR.sinEnlace()) {
                SaDuJoErCasilla saDuJoErC = saDuJoErPorMarca == null ? null : saDuJoErPorMarca.get(saDuJoErId);
                saDuJoErNombres.add(saDuJoErC == null ? "marca " + saDuJoErId : saDuJoErC.saDuJoErEtiqueta());
            }
            LOG.info("[Cámara] Sin posición segura (no se puede setear así): {}", String.join(", ", saDuJoErNombres));
        }
        if (!saDuJoErR.faltantes().isEmpty()) {
            List<String> saDuJoErNombres = new ArrayList<>();
            for (Integer saDuJoErId : saDuJoErR.faltantes()) {
                SaDuJoErCasilla saDuJoErC = saDuJoErPorMarca == null ? null : saDuJoErPorMarca.get(saDuJoErId);
                saDuJoErNombres.add(saDuJoErC == null ? "marca " + saDuJoErId : saDuJoErC.saDuJoErEtiqueta());
            }
            LOG.info("[Cámara] Faltan: {}", String.join(", ", saDuJoErNombres));
        }
    }

    /** Tarea de cámara: lo que se muestra en el panel también queda en led-setup.log. */
    private <T> void saDuJoErEjecutar(String saDuJoErTitulo, SaDuJoErFuncionLog<T> saDuJoErTrabajo, Consumer<T> saDuJoErFin) {
        saDuJoErEjecutar(saDuJoErTitulo, saDuJoErTrabajo, saDuJoErFin, true);
    }

    /**
     * @param registrar {@code true} para copiar al registro permanente cada mensaje del panel. Las operaciones
     *                  con la tarjeta pasan {@code false} porque {@code TarjetaNovastarService} ya los registra
     *                  como «[Servicio] …» (así no se duplican).
     */
    private <T> void saDuJoErEjecutar(String saDuJoErTitulo, SaDuJoErFuncionLog<T> saDuJoErTrabajo, Consumer<T> saDuJoErFin, boolean saDuJoErRegistrar) {
        ocupado = true;
        saDuJoErBotones();
        txtRegistroCamara.setVisible(true);
        txtRegistroCamara.setManaged(true);
        txtRegistroCamara.appendText(saDuJoErTitulo + "\n");
        if (saDuJoErRegistrar) {
            LOG.info("[Cámara] {}", saDuJoErTitulo);
        }
        Consumer<String> saDuJoErLog = saDuJoErConsumidorConRegistro(
                saDuJoErM -> Platform.runLater(() -> txtRegistroCamara.appendText(saDuJoErM + "\n")), saDuJoErRegistrar);
        Task<T> saDuJoErT = new Task<>() {
            @Override
            protected T call() throws Exception {
                return saDuJoErTrabajo.saDuJoErAplicar(saDuJoErLog);
            }
        };
        saDuJoErT.setOnSucceeded(saDuJoErE -> {
            ocupado = false;
            saDuJoErFin.accept(saDuJoErT.getValue());
            saDuJoErBotones();
        });
        saDuJoErT.setOnFailed(saDuJoErE -> {
            ocupado = false;
            Throwable saDuJoErEx = saDuJoErT.getException();
            String saDuJoErMsg = saDuJoErMensajeDeError(saDuJoErEx);
            // con la excepción al final, el registro guarda también la traza completa
            LOG.warn("[Interfaz] {} falló: {}", saDuJoErTitulo, saDuJoErMsg, saDuJoErEx);
            txtRegistroCamara.appendText("✖ " + saDuJoErMsg + "\n");
            notificador.saDuJoErError(saDuJoErMsg);
            saDuJoErBotones();
        });
        Thread saDuJoErHilo = new Thread(saDuJoErT, saDuJoErTitulo.startsWith("Numerando") || saDuJoErTitulo.startsWith("Seteando")
                || saDuJoErTitulo.startsWith("Guardando") || saDuJoErTitulo.startsWith("Restaurando") ? "tarjeta-novastar" : "camara");
        saDuJoErHilo.setDaemon(true);
        saDuJoErHilo.start();
    }
}
