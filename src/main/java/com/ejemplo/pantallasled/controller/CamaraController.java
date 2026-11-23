package com.ejemplo.pantallasled.controller;

import com.ejemplo.pantallasled.camara.AnalizadorFotos;
import com.ejemplo.pantallasled.camara.AnalizadorFotos.Resultado;
import com.ejemplo.pantallasled.camara.CamaraWeb;
import com.ejemplo.pantallasled.camara.Casilla;
import com.ejemplo.pantallasled.camara.Destello;
import com.ejemplo.pantallasled.camara.DetectorMarcas;
import com.ejemplo.pantallasled.camara.DetectorMarcas.Marca;
import com.ejemplo.pantallasled.camara.DibujoPatron;
import com.ejemplo.pantallasled.camara.MapaDesdeCeldas;
import com.ejemplo.pantallasled.camara.PantallasGuardadasService;
import com.ejemplo.pantallasled.camara.PlanNumeracion;
import com.ejemplo.pantallasled.camara.PlanNumeracion.Numeracion;
import com.ejemplo.pantallasled.model.PantallaGuardada;
import com.ejemplo.pantallasled.service.TarjetaNovastarService;
import com.ejemplo.pantallasled.tarjeta.InfoTarjeta;
import com.ejemplo.pantallasled.tarjeta.PlanSeteo;
import com.ejemplo.pantallasled.tarjeta.ResultadoSeteo;
import com.ejemplo.pantallasled.ui.EstadoSesion;
import com.ejemplo.pantallasled.ui.Notificador;
import com.ejemplo.pantallasled.ui.VentanaNumeracion;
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
public class CamaraController {

    private static final Logger LOG = LoggerFactory.getLogger(CamaraController.class);
    /** Niveles de gris de la rafaga con webcam: alguno se ve bien aunque haya sol o el brillo este alto. */
    private static final int[] GRISES_RAFAGA = {230, 180, 140, 110, 80};

    private final TarjetaNovastarService tarjetas;
    private final PantallasGuardadasService guardadas;
    private final EstadoSesion estado;
    private final Notificador notificador;
    private final VentanaNumeracion ventana;

    @FXML private Label lblEstadoCamara;
    @FXML private ComboBox<Screen> cbMonitorLed;
    @FXML private ComboBox<Integer> cbWebcam;
    @FXML private Slider sldGris;
    @FXML private VBox boxGuardadas;
    @FXML private ComboBox<PantallaGuardada> cbGuardadas;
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

    private Numeracion numeracion;
    private Path respaldoOriginal;
    private final List<List<Marca>> fotos = new ArrayList<>();
    private int fotoWebcam = -1;
    private Resultado resultado;
    private PlanSeteo planAplicado;
    private Path respaldoAplicado;
    private Map<String, int[]> posicionesAplicadas;
    private boolean ocupado;
    /** true mientras la ventana del LED muestra la numeración (no la comprobación ni el destello). */
    private boolean muestraNumeracion;

    @FXML
    public void initialize() {
        cargarMonitores();
        cbWebcam.getItems().setAll(0, 1, 2, 3);
        cbWebcam.setConverter(convertidor(i -> "Cámara " + (i + 1)));
        cbWebcam.setValue(0);
        cbGuardadas.setConverter(convertidor(p -> p.getNombre() + " (" + p.getGabinetesAncho() + "×"
                + p.getGabinetesAlto() + " gabinetes)"));
        // «Colocar a mano» solo se muestra cuando la foto dejó gabinetes sin ubicar.
        paneDetallesCamara.visibleProperty().bind(txtRegistroCamara.visibleProperty());
        paneDetallesCamara.managedProperty().bind(txtRegistroCamara.visibleProperty());
        boxColocar.visibleProperty().bind(javafx.beans.binding.Bindings.isNotEmpty(cbFaltantes.getItems()));
        boxColocar.managedProperty().bind(boxColocar.visibleProperty());
        cbFaltantes.setConverter(convertidor(id -> numeracion == null || !numeracion.porMarca().containsKey(id)
                ? String.valueOf(id) : numeracion.porMarca().get(id).etiqueta()));
        estado.tarjetaProperty().addListener((o, a, t) -> tarjetaCambio());
        chkNoProbadoCamara.selectedProperty().addListener((o, a, b) -> botones());
        cbMonitorLed.valueProperty().addListener((o, a, b) -> botones());
        cbGuardadas.valueProperty().addListener((o, a, b) -> botones());
        // Cambiar el gris con la numeración en pantalla solo redibuja el VIDEO: no vuelve a escribir la tarjeta
        sldGris.valueProperty().addListener((o, a, b) -> {
            if (!sldGris.isValueChanging()) {
                redibujarGris();
            }
        });
        sldGris.valueChangingProperty().addListener((o, a, cambiando) -> {
            if (!cambiando) {
                redibujarGris();
            }
        });
        lienzoMapa.setOnMouseClicked(e -> colocarAMano(e.getX(), e.getY()));
        tarjetaCambio();
    }

    // ------------------------------------------------------------------ estado

    private void tarjetaCambio() {
        InfoTarjeta t = estado.tarjetaProperty().get();
        numeracion = null;
        fotos.clear();
        fotoWebcam = -1;
        resultado = null;
        planAplicado = null;
        lblEstadoCamara.setText(t == null
                ? "Primero busca la tarjeta en el paso 1: la app lee cuántas receptoras hay y de qué tamaño."
                : t.nombre() + ": " + t.totalReceptoras() + (t.totalReceptoras() == 1 ? " receptora" : " receptoras")
                + ". Numera, toma la foto y la app arma el mapa sola.");
        List<PantallaGuardada> coinciden = t == null ? List.of() : guardadas.coincidentes(t);
        cbGuardadas.getItems().setAll(coinciden);
        cbGuardadas.setValue(coinciden.isEmpty() ? null : coinciden.get(0));
        boxGuardadas.setVisible(!coinciden.isEmpty());
        boxGuardadas.setManaged(!coinciden.isEmpty());
        mostrarResultado();
        botones();
    }

    private void botones() {
        InfoTarjeta t = estado.tarjetaProperty().get();
        boolean numerado = numeracion != null && respaldoOriginal != null;
        boolean listo = resultado != null && resultado.completo();
        btnNumerar.setDisable(ocupado || t == null);
        btnWebcam.setDisable(ocupado || !numerado);
        btnAbrirFotos.setDisable(ocupado || !numerado);
        btnDestello.setDisable(ocupado || !numerado || fotoWebcam < 0 || resultado == null || resultado.faltantes().isEmpty());
        btnSetearMapa.setDisable(ocupado || !listo || (!planFinal().probado() && !chkNoProbadoCamara.isSelected()));
        btnGuardarCamara.setDisable(ocupado || planAplicado == null);
        btnGuardarPantalla.setDisable(ocupado || posicionesAplicadas == null);
        btnCancelarCamara.setDisable(ocupado || respaldoOriginal == null);
        btnSetearGuardada.setDisable(ocupado || t == null || cbGuardadas.getValue() == null
                || !chkNoProbadoCamara.isSelected() && !PantallasGuardadasService.plan(cbGuardadas.getValue(), t).probado());
        progresoCamara.setVisible(ocupado);
        progresoCamara.setManaged(ocupado);
        resaltarSiguiente(numerado, listo);
        actualizarCasilla();
    }

    /** Solo el paso que toca ahora va en azul: así se sabe qué pulsar sin leer nada. */
    private void resaltarSiguiente(boolean numerado, boolean listo) {
        Button siguiente = planAplicado != null ? btnGuardarCamara
                : listo ? btnSetearMapa
                : numerado ? btnAbrirFotos
                : btnNumerar;
        for (Button b : List.of(btnNumerar, btnAbrirFotos, btnSetearMapa, btnGuardarCamara)) {
            b.getStyleClass().remove("accent");
            if (b == siguiente) {
                b.getStyleClass().add("accent");
            }
        }
    }

    /**
     * La casilla «no probado» solo aparece si lo que se va a escribir NO es el caso probado (1 receptora
     * 128×128 en P1). Con tu gabinete único queda oculta, como dice la guía. Al ocultarse se desmarca.
     */
    private void actualizarCasilla() {
        InfoTarjeta t = estado.tarjetaProperty().get();
        boolean hace = false;
        if (t != null) {
            Screen m = cbMonitorLed.getValue();
            if (m != null) {
                int[] r = VentanaNumeracion.resolucion(m);
                hace = !PlanNumeracion.crear(t, r[0], r[1]).plan().probado();
            }
            if (cbGuardadas.getValue() != null && !PantallasGuardadasService.plan(cbGuardadas.getValue(), t).probado()) {
                hace = true;
            }
            if (resultado != null && numeracion != null && resultado.completo() && !planFinal().probado()) {
                hace = true;
            }
        }
        chkNoProbadoCamara.setVisible(hace);
        chkNoProbadoCamara.setManaged(hace);
        if (!hace && chkNoProbadoCamara.isSelected()) {
            chkNoProbadoCamara.setSelected(false);
        }
    }

    @FXML
    void cerrarVideoLed() {
        LOG.info("[Interfaz] Botón Cerrar video del LED pulsado");
        ventana.cerrar();
        muestraNumeracion = false;
    }

    private PlanSeteo planFinal() {
        InfoTarjeta t = estado.tarjetaProperty().get();
        if (resultado == null || numeracion == null || t == null) {
            return new PlanSeteo(List.of(), List.of("Sin mapa."), List.of(), false);
        }
        return MapaDesdeCeldas.plan(t, resultado.posiciones(numeracion.porMarca()), "Cámara");
    }

    // ------------------------------------------------------------------ 1. numerar

    @FXML
    void numerar() {
        InfoTarjeta t = estado.tarjetaProperty().get();
        Screen monitor = cbMonitorLed.getValue();
        if (t == null || monitor == null) {
            return;
        }
        int[] res = VentanaNumeracion.resolucion(monitor);
        Numeracion n = PlanNumeracion.crear(t, res[0], res[1]);
        LOG.info("[Interfaz] Botón Numerar pulsado ({} receptoras, video {}x{})", t.totalReceptoras(), res[0], res[1]);
        if (!n.sePuede()) {
            notificador.error(String.join(" ", n.errores().isEmpty() ? n.plan().errores() : n.errores()));
            return;
        }
        if (!n.plan().probado() && !chkNoProbadoCamara.isSelected()) {
            LOG.info("[Interfaz] Numerar bloqueado: falta marcar la casilla «no probado» (no se escribió nada)");
            notificador.error("Marca la casilla de configuración no probada para numerar varias receptoras.");
            return;
        }
        String yaNumerado = numeracion != null
                ? "ATENCIÓN: la pantalla YA está numerada. Si continúas se vuelve a escribir en la tarjeta (otra vez"
                + " en RAM, con otro respaldo). Para cambiar solo el gris de las marcas NO hace falta: mueve el"
                + " control.\n\n"
                : "";
        String texto = yaNumerado + "Mapa TEMPORAL para numerar los gabinetes (solo memoria de trabajo, NO se guarda):\n\n"
                + n.plan().describir() + "\n\nAntes se hace un respaldo del estado actual. «3 Setear mapa» reemplaza este"
                + " mapa temporal por el de la foto; «Cancelar y restaurar» vuelve a ese respaldo. No se toca el"
                + " brillo, el firmware ni la configuración de los módulos.";
        if (numeracion != null) {
            LOG.info("[Interfaz] Numerar pulsado con la pantalla ya numerada; el diálogo lo advierte");
        }
        if (!notificador.confirmar(numeracion != null ? "¿Numerar OTRA VEZ?" : "¿Numerar los gabinetes?", texto)) {
            LOG.info("[Interfaz] Numerar cancelado por el usuario: no se escribió nada");
            return;
        }
        LOG.info("[Interfaz] Numerar confirmado por el usuario");
        boolean permitir = chkNoProbadoCamara.isSelected();
        tarea("Numerando…", log -> tarjetas.setear(t.puertoSerie(), n.plan(), false, permitir, log), r -> {
            if (r.correcto()) {
                if (respaldoOriginal == null) {
                    respaldoOriginal = r.respaldo();
                }
                numeracion = n;
                fotos.clear();
                fotoWebcam = -1;
                resultado = null;
                planAplicado = null;
                posicionesAplicadas = null;
                ventana.mostrar(monitor, DibujoPatron.png(DibujoPatron.numeracion(res[0], res[1], n.casillas(), gris())));
                muestraNumeracion = true;
                notificador.exito("Gabinetes numerados. Toma la foto con la webcam o con el celular.");
            }
            mostrarResultado();
        });
    }

    /** Vuelve a dibujar la numeración con el gris nuevo. Solo video: ninguna escritura en la tarjeta. */
    private void redibujarGris() {
        Screen monitor = cbMonitorLed.getValue();
        if (!muestraNumeracion || numeracion == null || ocupado || monitor == null || !ventana.estaAbierta()) {
            return;
        }
        int[] res = VentanaNumeracion.resolucion(monitor);
        ventana.mostrar(monitor, DibujoPatron.png(DibujoPatron.numeracion(res[0], res[1], numeracion.casillas(), gris())));
        LOG.info("[Interfaz] Gris de las marcas: {} (solo cambia el video del LED; no se escribe en la tarjeta)", gris());
    }

    private int gris() {
        return (int) Math.round(sldGris.getValue());
    }

    // ------------------------------------------------------------------ 2. fotos

    @FXML
    void fotosWebcam() {
        Screen monitor = cbMonitorLed.getValue();
        int[] res = VentanaNumeracion.resolucion(monitor);
        int cam = cbWebcam.getValue();
        LOG.info("[Interfaz] Botón Fotos con webcam pulsado (cámara {})", cam + 1);
        analizarEnFondo("Tomando ráfaga con la cámara " + (cam + 1) + "…", log -> {
            List<Mat> rafaga = new ArrayList<>();
            try (CamaraWeb c = new CamaraWeb(cam)) {
                for (int g : GRISES_RAFAGA) {
                    enFx(() -> ventana.mostrar(monitor, DibujoPatron.png(DibujoPatron.numeracion(res[0], res[1],
                            numeracion.casillas(), g))));
                    Thread.sleep(450);
                    rafaga.add(c.foto());
                    log.accept("  Foto con marcas en gris " + g);
                }
            } finally {
                enFx(() -> ventana.mostrar(monitor, DibujoPatron.png(DibujoPatron.numeracion(res[0], res[1],
                        numeracion.casillas(), gris()))));
            }
            List<Marca> marcas = DetectorMarcas.detectarRafaga(rafaga);
            log.accept("  Marcas encontradas: " + marcas.size() + " de " + numeracion.casillas().size());
            return List.of(marcas);
        }, true);
    }

    @FXML
    void abrirFotos() {
        FileChooser fc = new FileChooser();
        fc.setTitle("Fotos de la pantalla numerada (puedes elegir varias)");
        fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Fotos", "*.jpg", "*.jpeg", "*.png", "*.JPG", "*.PNG"));
        List<File> elegidas = fc.showOpenMultipleDialog(lblEstadoCamara.getScene().getWindow());
        if (elegidas == null || elegidas.isEmpty()) {
            return;
        }
        analizarArchivos(elegidas);
    }

    /** Analiza fotos ya elegidas (todas juntas, en cualquier orden). */
    void analizarArchivos(List<File> elegidas) {
        LOG.info("[Interfaz] Abrir fotos: {} archivo(s)", elegidas.size());
        List<File> lista = List.copyOf(elegidas);
        analizarEnFondo("Analizando " + lista.size() + (lista.size() == 1 ? " foto…" : " fotos…"), log -> {
            List<List<Marca>> todas = new ArrayList<>();
            for (File f : lista) {
                List<Marca> marcas = DetectorMarcas.detectar(DetectorMarcas.leer(f.toPath()));
                log.accept("  " + f.getName() + ": " + describirMarcas(marcas, numeracion.porMarca().keySet()));
                todas.add(marcas);
            }
            return todas;
        }, false);
    }

    /** Detecta en segundo plano, suma las fotos y vuelve a analizar todas juntas. */
    private void analizarEnFondo(String titulo, FuncionLog<List<List<Marca>>> deteccion, boolean esWebcam) {
        ejecutar(titulo, log -> {
            long t0 = System.nanoTime();
            List<List<Marca>> nuevas = deteccion.aplicar(log);
            fotos.addAll(nuevas);
            if (esWebcam) {
                fotoWebcam = fotos.size() - 1;
            }
            Resultado r = AnalizadorFotos.analizar(new ArrayList<>(fotos), numeracion.porMarca());
            log.accept(String.format("  Análisis de %d foto(s): %d ms", fotos.size(), (System.nanoTime() - t0) / 1_000_000));
            return r;
        }, r -> {
            resultado = r;
            registrarResultado(r, numeracion.porMarca());
            mostrarResultado();
        });
    }

    @FXML
    void limpiarFotos() {
        LOG.info("[Interfaz] Botón Limpiar fotos pulsado: se quitaron {} foto(s) (no escribe en la tarjeta)", fotos.size());
        fotos.clear();
        fotoWebcam = -1;
        resultado = null;
        mostrarResultado();
        botones();
    }

    // ------------------------------------------------------------------ 3. faltantes

    @FXML
    void buscarConDestello() {
        Screen monitor = cbMonitorLed.getValue();
        int[] res = VentanaNumeracion.resolucion(monitor);
        int cam = cbWebcam.getValue();
        List<Integer> faltan = new ArrayList<>(resultado.faltantes());
        LOG.info("[Interfaz] Botón Destello pulsado: {} faltantes", faltan.size());
        ejecutar("Modo destello (" + faltan.size() + " gabinetes)…", log -> {
            Resultado r = resultado;
            Map<Integer, Casilla> casillas = numeracion.porMarca();
            try (CamaraWeb c = new CamaraWeb(cam)) {
                enFx(() -> ventana.mostrar(monitor, DibujoPatron.png(DibujoPatron.destello(res[0], res[1], null, 255))));
                Thread.sleep(450);
                Mat negro = c.foto();
                for (int id : faltan) {
                    Casilla k = casillas.get(id);
                    enFx(() -> ventana.mostrar(monitor, DibujoPatron.png(DibujoPatron.destello(res[0], res[1], k, 255))));
                    Thread.sleep(450);
                    Point p = Destello.ubicar(negro, c.foto());
                    int[] celda = p == null ? null : AnalizadorFotos.celdaDeDestello(r, fotoWebcam, p);
                    if (celda == null) {
                        log.accept("  " + k.etiqueta() + ": no se vio el destello. Colócalo a mano.");
                    } else {
                        r = r.conCelda(id, celda[0], celda[1]);
                        log.accept("  " + k.etiqueta() + ": encontrado.");
                    }
                }
            } finally {
                enFx(() -> ventana.mostrar(monitor, DibujoPatron.png(DibujoPatron.numeracion(res[0], res[1],
                        numeracion.casillas(), gris()))));
            }
            return r;
        }, r -> {
            resultado = r;
            mostrarResultado();
        });
    }

    /** Clic en el dibujo: coloca el gabinete faltante elegido en esa celda. */
    private void colocarAMano(double x, double y) {
        Integer id = cbFaltantes.getValue();
        if (resultado == null || id == null || ocupado) {
            return;
        }
        double[] g = geometriaLienzo();
        int col = (int) Math.floor((x - g[0]) / g[2]) - 1;
        int fila = (int) Math.floor((y - g[1]) / g[2]) - 1;
        LOG.info("[Interfaz] Gabinete {} colocado a mano en {},{}", id, col, fila);
        resultado = resultado.conCelda(id, col, fila);
        mostrarResultado();
    }

    // ------------------------------------------------------------------ 4/5. setear y guardar

    @FXML
    void setearMapa() {
        InfoTarjeta t = estado.tarjetaProperty().get();
        PlanSeteo plan = planFinal();
        if (t == null || !plan.sePuedeSetear()) {
            notificador.error(String.join(" ", plan.errores()));
            return;
        }
        Map<String, int[]> pos = resultado.posiciones(numeracion.porMarca());
        aplicar(t, plan, pos, numeracion.casillas());
    }

    @FXML
    void setearGuardada() {
        InfoTarjeta t = estado.tarjetaProperty().get();
        PantallaGuardada p = cbGuardadas.getValue();
        if (t == null || p == null) {
            return;
        }
        PlanSeteo plan = PantallasGuardadasService.plan(p, t);
        if (!plan.sePuedeSetear()) {
            notificador.error(String.join(" ", plan.errores()));
            return;
        }
        LOG.info("[Interfaz] Setear pantalla guardada «{}»", p.getNombre());
        Screen monitor = cbMonitorLed.getValue();
        int[] res = VentanaNumeracion.resolucion(monitor);
        // casillas solo para el dibujo de comprobacion (tamano y numero de cada receptora)
        Numeracion n = PlanNumeracion.crear(t, Math.max(res[0], 4096), Math.max(res[1], 4096));
        // «usada» solo cambia si el seteo se confirmó y salió bien (antes cambiaba aunque se cancelara)
        aplicar(t, plan, PantallasGuardadasService.textoAMapa(p.getMapa()), n.casillas(), () -> guardadas.marcarUsada(p));
    }

    private void aplicar(InfoTarjeta t, PlanSeteo plan, Map<String, int[]> pos, List<Casilla> casillas) {
        aplicar(t, plan, pos, casillas, () -> { });
    }

    private void aplicar(InfoTarjeta t, PlanSeteo plan, Map<String, int[]> pos, List<Casilla> casillas,
                         Runnable siSaleBien) {
        String texto = "Se escribirá en " + t.nombre() + " (" + t.puertoSerie() + ") el mapa detectado:\n\n"
                + plan.describir() + "\n\nSolo memoria de trabajo: todavía NO se guarda. Después mira el LED: cada"
                + " gabinete debe mostrar su número derecho y los bordes deben formar una cuadrícula continua.";
        LOG.info("[Interfaz] Botón Setear mapa pulsado; se muestra la confirmación");
        if (!notificador.confirmar("¿Setear el mapa?", texto)) {
            LOG.info("[Interfaz] Setear mapa cancelado por el usuario: no se escribió nada");
            return;
        }
        LOG.info("[Interfaz] Setear mapa confirmado por el usuario");
        Screen monitor = cbMonitorLed.getValue();
        int[] res = VentanaNumeracion.resolucion(monitor);
        boolean permitir = chkNoProbadoCamara.isSelected();
        tarea("Seteando el mapa…", log -> tarjetas.setear(t.puertoSerie(), plan, false, permitir, log), r -> {
            if (r.correcto()) {
                if (respaldoOriginal == null) {
                    respaldoOriginal = r.respaldo();
                }
                planAplicado = plan;
                respaldoAplicado = r.respaldo();
                posicionesAplicadas = pos;
                ventana.mostrar(monitor, DibujoPatron.png(DibujoPatron.comprobacion(res[0], res[1], casillas, pos, 200)));
                muestraNumeracion = false;
                siSaleBien.run();
                notificador.exito("Mapa aplicado. Mira el LED y, si se ve bien, pulsa Guardar en la tarjeta.");
            }
        });
    }

    @FXML
    void guardarTarjeta() {
        InfoTarjeta t = estado.tarjetaProperty().get();
        if (t == null || planAplicado == null) {
            return;
        }
        LOG.info("[Interfaz] Botón Guardar en la tarjeta (cámara) pulsado; se muestra la confirmación");
        if (!notificador.confirmar("¿Guardar en la tarjeta?", "Se guardará en la emisora y en las receptoras:\n\n"
                + planAplicado.describir() + "\n\nGuarda solo si ya viste en el LED que todo está en su lugar. La"
                + " emisora puede tardar (se espera hasta 5 s); si no confirma, NO se repite.")) {
            LOG.info("[Interfaz] Guardar (cámara) cancelado por el usuario");
            return;
        }
        LOG.info("[Interfaz] Guardar (cámara) confirmado por el usuario");
        PlanSeteo p = planAplicado;
        tarea("Guardando…", log -> tarjetas.guardar(t.puertoSerie(), p, respaldoAplicado, log), r -> {
            if (r.correcto()) {
                planAplicado = null;
                respaldoOriginal = null;     // lo guardado es ahora el estado bueno
                notificador.exito("Guardado. Ponle un nombre con «Recordar pantalla» para setearla rápido la próxima vez.");
            }
        });
    }

    @FXML
    void guardarPantalla() {
        InfoTarjeta t = estado.tarjetaProperty().get();
        if (t == null || posicionesAplicadas == null) {
            return;
        }
        TextInputDialog d = new TextInputDialog("Pantalla " + t.totalReceptoras() + " gabinetes");
        d.initOwner(lblEstadoCamara.getScene().getWindow());   // si no, puede quedar detrás de la principal
        d.setTitle("Recordar pantalla");
        d.setHeaderText("Nombre para esta pantalla (por ejemplo, Escenario Plaza Norte)");
        LOG.info("[Interfaz] Botón Recordar pantalla pulsado; se pide el nombre");
        d.showAndWait().ifPresentOrElse(nombre -> {
            try {
                PantallaGuardada p = guardadas.guardar(nombre, t, posicionesAplicadas);
                LOG.info("[Interfaz] Pantalla recordada «{}»", p.getNombre());
                notificador.exito("Pantalla «" + p.getNombre() + "» guardada en la app.");
                tarjetaCambioConservando();
            } catch (RuntimeException e) {
                LOG.warn("[Interfaz] Recordar pantalla falló: {}", mensajeDeError(e), e);
                notificador.error(mensajeDeError(e));
            }
        }, () -> LOG.info("[Interfaz] Recordar pantalla cancelado: no se guardó nada"));
    }

    private void tarjetaCambioConservando() {
        InfoTarjeta t = estado.tarjetaProperty().get();
        List<PantallaGuardada> coinciden = t == null ? List.of() : guardadas.coincidentes(t);
        cbGuardadas.getItems().setAll(coinciden);
        cbGuardadas.setValue(coinciden.isEmpty() ? null : coinciden.get(0));
        boxGuardadas.setVisible(!coinciden.isEmpty());
        boxGuardadas.setManaged(!coinciden.isEmpty());
        botones();
    }

    @FXML
    void cancelarYRestaurar() {
        InfoTarjeta t = estado.tarjetaProperty().get();
        if (t == null || respaldoOriginal == null) {
            return;
        }
        if (!notificador.confirmar("¿Cancelar y volver a como estaba?", "Se vuelve a escribir en RAM el respaldo "
                + respaldoOriginal.getFileName() + " (el estado de antes de numerar). No se guarda nada.")) {
            return;
        }
        LOG.info("[Interfaz] Cancelar cámara y restaurar {}", respaldoOriginal.getFileName());
        Path archivo = respaldoOriginal;
        tarea("Restaurando…", log -> tarjetas.restaurar(t.puertoSerie(), archivo, false, log), r -> {
            if (r.correcto()) {
                ventana.cerrar();
                muestraNumeracion = false;
                respaldoOriginal = null;
                numeracion = null;
                fotos.clear();
                resultado = null;
                planAplicado = null;
                posicionesAplicadas = null;
                mostrarResultado();
            }
        });
    }

    // ------------------------------------------------------------------ dibujo del mapa detectado

    private void mostrarResultado() {
        boxAvisosCamara.getChildren().clear();
        GraphicsContext g = lienzoMapa.getGraphicsContext2D();
        g.setFill(Color.web("#11151c"));
        g.fillRect(0, 0, lienzoMapa.getWidth(), lienzoMapa.getHeight());
        cbFaltantes.getItems().clear();
        // El dibujo del mapa solo ocupa lugar cuando hay un resultado que mostrar.
        lienzoMapa.setVisible(resultado != null);
        lienzoMapa.setManaged(resultado != null);
        if (resultado == null) {
            lblResultado.setText(numeracion == null ? "" : "Numerados. Ahora toma la foto y ábrela.");
            botones();
            return;
        }
        Map<Integer, Casilla> cas = numeracion.porMarca();
        List<Integer> sinLugar = resultado.sinEnlace();
        String estadoMapa;
        if (!resultado.faltantes().isEmpty()) {
            estadoMapa = ". Faltan " + resultado.faltantes().size() + ": elige uno abajo y haz clic en su lugar.";
        } else if (!sinLugar.isEmpty()) {
            estadoMapa = ", pero no sé dónde van " + sinLugar.size()
                    + " (punteados). Saca una foto de frente con todos juntos, o colócalos a mano.";
        } else {
            estadoMapa = resultado.errores().isEmpty() ? ". Pulsa 3 Setear mapa." : ".";
        }
        lblResultado.setText((sinLugar.isEmpty() ? "Ubicados " : "Vistos ") + resultado.celdas().size() + " de "
                + cas.size() + estadoMapa);
        resultado.errores().forEach(e -> boxAvisosCamara.getChildren().add(ConexionTarjetaController.alerta(e, false)));
        resultado.avisos().forEach(a -> boxAvisosCamara.getChildren().add(ConexionTarjetaController.aviso(a)));
        if (resultado.completo()) {
            PlanSeteo plan = planFinal();
            plan.errores().forEach(e -> boxAvisosCamara.getChildren().add(ConexionTarjetaController.alerta(e, false)));
            if (plan.sePuedeSetear()) {
                LOG.info("[Cámara] Mapa completo: {}", plan.resumen());
            }
        }
        // A mano se colocan los que faltan y los que se vieron sin saber dónde van
        List<Integer> aColocar = new ArrayList<>(resultado.faltantes());
        aColocar.addAll(sinLugar);
        cbFaltantes.getItems().setAll(aColocar);
        if (!aColocar.isEmpty()) {
            cbFaltantes.setValue(aColocar.get(0));
        }
        double[] geo = geometriaLienzo();
        double ox = geo[0];
        double oy = geo[1];
        double lado = geo[2];
        g.setTextAlign(TextAlignment.CENTER);
        g.setFont(Font.font(Math.max(8, lado / 5)));
        resultado.celdas().forEach((id, c) -> {
            Casilla k = cas.get(id);
            double x = ox + (c[0] + 1) * lado;
            double y = oy + (c[1] + 1) * lado;
            Color col = k.puerto() % 2 == 0 ? Color.web("#f0a020") : Color.web("#e04848");
            boolean provisorio = sinLugar.contains(id);
            g.setFill(col.deriveColor(0, 1, provisorio ? 0.15 : 0.35, 1));
            g.fillRect(x + 1, y + 1, lado - 2, lado - 2);
            g.setStroke(col);
            g.setLineDashes(provisorio ? new double[]{6, 6} : null);
            g.strokeRect(x + 1, y + 1, lado - 2, lado - 2);
            g.setLineDashes(null);
            g.setFill(Color.WHITE);
            g.fillText(String.format("P:%02d", k.puerto() + 1), x + lado / 2, y + lado * 0.42);
            g.fillText(String.format("#%03d", k.indice() + 1), x + lado / 2, y + lado * 0.72);
        });
        botones();
    }

    /** {origenX, origenY, lado de celda}: el mapa se dibuja con una celda libre alrededor para colocar a mano. */
    private double[] geometriaLienzo() {
        int cols = 3;
        int filas = 3;
        if (resultado != null && !resultado.celdas().isEmpty()) {
            cols = resultado.celdas().values().stream().mapToInt(c -> c[0]).max().orElse(0) + 3;
            filas = resultado.celdas().values().stream().mapToInt(c -> c[1]).max().orElse(0) + 3;
        }
        double lado = Math.min(lienzoMapa.getWidth() / cols, lienzoMapa.getHeight() / filas);
        double ox = (lienzoMapa.getWidth() - lado * cols) / 2;
        double oy = (lienzoMapa.getHeight() - lado * filas) / 2;
        return new double[]{ox, oy, lado};
    }

    // ------------------------------------------------------------------ utilidades

    private void cargarMonitores() {
        List<Screen> monitores = Screen.getScreens();
        cbMonitorLed.getItems().setAll(monitores);
        // Windows numera los monitores a su manera; aquí se nombran por su lugar y tamaño, y «Identificar»
        // muestra el número en cada uno (Prueba 8: Windows decía «Monitor 3» y la app «Monitor 2»).
        cbMonitorLed.setConverter(convertidor(s -> {
            int[] r = VentanaNumeracion.resolucion(s);
            return "Monitor " + (cbMonitorLed.getItems().indexOf(s) + 1) + " · " + r[0] + "×" + r[1] + " · "
                    + lugarMonitor(s);
        }));
        cbMonitorLed.setValue(monitores.stream().filter(s -> !s.equals(Screen.getPrimary())).findFirst()
                .orElse(Screen.getPrimary()));
    }

    /** «principal», «a la derecha», «a la izquierda», «arriba» o «abajo» de la principal. */
    static String lugarMonitor(Screen s) {
        Screen p = Screen.getPrimary();
        if (s.equals(p)) {
            return "principal";
        }
        javafx.geometry.Rectangle2D a = s.getBounds();
        javafx.geometry.Rectangle2D b = p.getBounds();
        double dx = a.getMinX() + a.getWidth() / 2 - (b.getMinX() + b.getWidth() / 2);
        double dy = a.getMinY() + a.getHeight() / 2 - (b.getMinY() + b.getHeight() / 2);
        if (Math.abs(dx) >= Math.abs(dy)) {
            return dx > 0 ? "a la derecha" : "a la izquierda";
        }
        return dy > 0 ? "abajo" : "arriba";
    }

    /** Muestra 3 segundos un número grande en cada monitor. No escribe en la tarjeta. */
    @FXML
    void identificarMonitores() {
        LOG.info("[Interfaz] Botón Identificar monitores pulsado (no escribe en la tarjeta)");
        List<Screen> pantallas = cbMonitorLed.getItems();
        for (int i = 0; i < pantallas.size(); i++) {
            Screen sc = pantallas.get(i);
            javafx.geometry.Rectangle2D b = sc.getBounds();
            javafx.scene.control.Label n = new javafx.scene.control.Label(String.valueOf(i + 1));
            n.setStyle("-fx-font-size: 160px; -fx-font-weight: bold; -fx-text-fill: white;"
                    + " -fx-background-color: #2f9bff; -fx-padding: 10 60 10 60; -fx-background-radius: 24;");
            javafx.stage.Stage st = new javafx.stage.Stage(javafx.stage.StageStyle.TRANSPARENT);
            javafx.scene.Scene esc = new javafx.scene.Scene(new javafx.scene.layout.StackPane(n));
            esc.setFill(Color.TRANSPARENT);
            ((javafx.scene.layout.StackPane) esc.getRoot()).setStyle("-fx-background-color: transparent;");
            st.setScene(esc);
            st.setAlwaysOnTop(true);
            st.setX(b.getMinX() + b.getWidth() / 2 - 150);
            st.setY(b.getMinY() + b.getHeight() / 2 - 150);
            st.show();
            javafx.animation.PauseTransition p = new javafx.animation.PauseTransition(javafx.util.Duration.seconds(3));
            p.setOnFinished(e -> st.close());
            p.play();
        }
    }

    private static <T> StringConverter<T> convertidor(Function<T, String> f) {
        return new StringConverter<>() {
            @Override
            public String toString(T t) {
                return t == null ? "" : f.apply(t);
            }

            @Override
            public T fromString(String s) {
                return null;
            }
        };
    }

    @FunctionalInterface
    private interface FuncionLog<T> {
        T aplicar(Consumer<String> log) throws Exception;
    }

    private static void enFx(Runnable r) throws InterruptedException {
        java.util.concurrent.CountDownLatch hecho = new java.util.concurrent.CountDownLatch(1);
        Platform.runLater(() -> {
            try {
                r.run();
            } finally {
                hecho.countDown();
            }
        });
        hecho.await();
    }

    /** Operacion con la tarjeta (mismo hilo y registro que el resto de la app). */
    private void tarea(String titulo, Function<Consumer<String>, ResultadoSeteo> trabajo, Consumer<ResultadoSeteo> fin) {
        ejecutar(titulo, trabajo::apply, r -> {
            LOG.info("[Interfaz] {} terminó: {} - {}", titulo, r.correcto() ? "CORRECTO" : "NO CORRECTO", r.mensaje());
            txtRegistroCamara.appendText((r.correcto() ? "✔ " : "✖ ") + r.mensaje() + "\n");
            if (!r.correcto()) {
                notificador.error(r.mensaje());
            }
            fin.accept(r);
        }, false);
    }

    /** Copia cada mensaje al panel y, si {@code registrar}, también a led-setup.log como «[Cámara] …». */
    static Consumer<String> consumidorConRegistro(Consumer<String> panel, boolean registrar) {
        return m -> {
            if (registrar && m != null && !m.isBlank()) {
                LOG.info("[Cámara] {}", m.strip());
            }
            panel.accept(m);
        };
    }

    /**
     * «1 marcas» o, si la foto trae marcas que no son de esta numeración (reflejos, otra pantalla, ruido que
     * parece una marca), «25 marcas (24 de esta pantalla; ignoradas: 190)». Las ajenas no se usan en el mapa.
     */
    static String describirMarcas(List<Marca> marcas, java.util.Set<Integer> idsNumeracion) {
        AnalizadorFotos.Filtrado f = AnalizadorFotos.filtrar(marcas, idsNumeracion);
        List<Integer> deforma = descartadas(f, AnalizadorFotos.Descarte.FORMA);
        List<Integer> pequenas = descartadas(f, AnalizadorFotos.Descarte.PEQUENA);
        List<Integer> encima = descartadas(f, AnalizadorFotos.Descarte.ENCIMA);
        List<Integer> ajenas = f.usadas().stream().map(Marca::id).filter(id -> !idsNumeracion.contains(id))
                .sorted().toList();
        if (ajenas.isEmpty() && f.descartadas().isEmpty()) {
            return marcas.size() + " marcas";
        }
        int buenas = f.usadas().size() - ajenas.size();
        StringBuilder sb = new StringBuilder(marcas.size() + " marcas (" + buenas + " de esta pantalla");
        if (!deforma.isEmpty()) {
            sb.append("; descartadas por forma deformada: ").append(unir(deforma));
        }
        if (!pequenas.isEmpty()) {
            sb.append("; descartadas por diminutas: ").append(unir(pequenas));
        }
        if (!encima.isEmpty()) {
            sb.append("; descartadas por estar encima de otra: ").append(unir(encima));
        }
        if (!ajenas.isEmpty()) {
            sb.append("; ignoradas: ").append(unir(ajenas));
        }
        // Marcas de esta pantalla de buen tamaño que no se usaron (de costado o pisadas): avisar. La basura
        // diminuta que por casualidad tiene una id de la pantalla no merece aviso.
        double mayor = marcas.stream().mapToDouble(Marca::lado).max().orElse(0);
        List<Integer> propiasPerdidas = f.descartadas().stream()
                .filter(d -> idsNumeracion.contains(d.marca().id()))
                .filter(d -> d.marca().lado() >= AnalizadorFotos.TAMANO_MINIMO_RELATIVO * mayor)
                .map(d -> d.marca().id()).sorted().toList();
        if (!propiasPerdidas.isEmpty()) {
            sb.append("; ATENCIÓN: no se usaron marcas de esta pantalla (").append(unir(propiasPerdidas))
                    .append("): saca la foto más de frente");
        }
        return sb.append(")").toString();
    }

    private static List<Integer> descartadas(AnalizadorFotos.Filtrado f, AnalizadorFotos.Descarte motivo) {
        return f.descartadas().stream().filter(d -> d.motivo() == motivo).map(d -> d.marca().id()).sorted().toList();
    }

    private static String unir(List<Integer> ids) {
        return ids.stream().map(String::valueOf).collect(java.util.stream.Collectors.joining(", "));
    }

    /** Texto de un error para el panel y el registro; nunca vacío (antes salía «null» o «Error»). */
    static String mensajeDeError(Throwable ex) {
        if (ex == null) {
            return "Error desconocido";
        }
        String m = ex.getMessage();
        return m == null || m.isBlank() ? ex.getClass().getSimpleName() : m;
    }

    /**
     * Deja en led-setup.log el resultado completo del análisis: el resumen, cada error, cada aviso y qué
     * gabinetes faltan (antes solo quedaba el resumen y los errores solo se veían en el panel).
     */
    static void registrarResultado(Resultado r, Map<Integer, Casilla> porMarca) {
        if (r.sinEnlace().isEmpty()) {
            LOG.info("[Interfaz] Análisis: {} ubicadas, {} faltantes, {} errores", r.celdas().size(),
                    r.faltantes().size(), r.errores().size());
        } else {
            // «4 ubicadas, 3 sin posición segura» se leía como si las 4 estuvieran bien (Prueba 9, L1557)
            LOG.info("[Interfaz] Análisis: {} vistas ({} con posición segura, {} sin posición segura), {} faltantes,"
                            + " {} errores", r.celdas().size(), r.celdas().size() - r.sinEnlace().size(),
                    r.sinEnlace().size(), r.faltantes().size(), r.errores().size());
        }
        for (String e : r.errores()) {
            LOG.warn("[Cámara] Error de análisis: {}", e);
        }
        for (String a : r.avisos()) {
            LOG.info("[Cámara] Aviso de análisis: {}", a);
        }
        if (!r.sinEnlace().isEmpty()) {
            List<String> nombres = new ArrayList<>();
            for (Integer id : r.sinEnlace()) {
                Casilla c = porMarca == null ? null : porMarca.get(id);
                nombres.add(c == null ? "marca " + id : c.etiqueta());
            }
            LOG.info("[Cámara] Sin posición segura (no se puede setear así): {}", String.join(", ", nombres));
        }
        if (!r.faltantes().isEmpty()) {
            List<String> nombres = new ArrayList<>();
            for (Integer id : r.faltantes()) {
                Casilla c = porMarca == null ? null : porMarca.get(id);
                nombres.add(c == null ? "marca " + id : c.etiqueta());
            }
            LOG.info("[Cámara] Faltan: {}", String.join(", ", nombres));
        }
    }

    /** Tarea de cámara: lo que se muestra en el panel también queda en led-setup.log. */
    private <T> void ejecutar(String titulo, FuncionLog<T> trabajo, Consumer<T> fin) {
        ejecutar(titulo, trabajo, fin, true);
    }

    /**
     * @param registrar {@code true} para copiar al registro permanente cada mensaje del panel. Las operaciones
     *                  con la tarjeta pasan {@code false} porque {@code TarjetaNovastarService} ya los registra
     *                  como «[Servicio] …» (así no se duplican).
     */
    private <T> void ejecutar(String titulo, FuncionLog<T> trabajo, Consumer<T> fin, boolean registrar) {
        ocupado = true;
        botones();
        txtRegistroCamara.setVisible(true);
        txtRegistroCamara.setManaged(true);
        txtRegistroCamara.appendText(titulo + "\n");
        if (registrar) {
            LOG.info("[Cámara] {}", titulo);
        }
        Consumer<String> log = consumidorConRegistro(
                m -> Platform.runLater(() -> txtRegistroCamara.appendText(m + "\n")), registrar);
        Task<T> t = new Task<>() {
            @Override
            protected T call() throws Exception {
                return trabajo.aplicar(log);
            }
        };
        t.setOnSucceeded(e -> {
            ocupado = false;
            fin.accept(t.getValue());
            botones();
        });
        t.setOnFailed(e -> {
            ocupado = false;
            Throwable ex = t.getException();
            String msg = mensajeDeError(ex);
            // con la excepción al final, el registro guarda también la traza completa
            LOG.warn("[Interfaz] {} falló: {}", titulo, msg, ex);
            txtRegistroCamara.appendText("✖ " + msg + "\n");
            notificador.error(msg);
            botones();
        });
        Thread hilo = new Thread(t, titulo.startsWith("Numerando") || titulo.startsWith("Seteando")
                || titulo.startsWith("Guardando") || titulo.startsWith("Restaurando") ? "tarjeta-novastar" : "camara");
        hilo.setDaemon(true);
        hilo.start();
    }
}
