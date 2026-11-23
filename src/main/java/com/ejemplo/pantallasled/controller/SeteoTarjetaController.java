package com.ejemplo.pantallasled.controller;

import com.ejemplo.pantallasled.model.ResultadoPantalla;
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
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TextArea;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Paso 3: muestra el plan exacto, pide confirmacion, setea (con respaldo, relectura y vuelta atras) y,
 * en un paso aparte, guarda en la tarjeta.
 */
@Component
@RequiredArgsConstructor
public class SeteoTarjetaController {

    /** Lo que el usuario hizo en la interfaz queda en el registro, separado de lo que hizo el servicio. */
    private static final Logger LOG = LoggerFactory.getLogger(SeteoTarjetaController.class);

    private final TarjetaNovastarService tarjetas;
    private final EstadoSesion estado;
    private final Notificador notificador;
    private final AbridorArchivos abridor;

    @FXML private Label lblEstadoSeteo;
    @FXML private Label lblPlan;
    @FXML private Label lblResumenPlan;
    @FXML private VBox boxAvisos;
    @FXML private VBox boxNotas;
    @FXML private CheckBox chkNoProbado;
    @FXML private javafx.scene.layout.HBox boxSimulacion;
    @FXML private CheckBox chkSimular;
    @FXML private javafx.scene.control.ComboBox<String> cbGabineteReal;
    @FXML private Button btnSetear;
    @FXML private Button btnGuardarTarjeta;
    @FXML private Button btnRestaurar;
    @FXML private ProgressIndicator progresoSeteo;
    @FXML private TextArea txtRegistro;

    private PlanSeteo plan;
    /** Plan que se seteo con exito y todavia no se guardo, con su respaldo. */
    private PlanSeteo planAplicado;
    private Path respaldoAplicado;
    /** true si lo pendiente de guardar viene de "Restaurar respaldo" (no depende del proyecto abierto). */
    private boolean aplicadoEsRespaldo;
    private boolean ocupado;
    private boolean llenandoCombo;

    @FXML
    public void initialize() {
        estado.resultadoSeteoProperty().addListener((o, a, r) -> recalcular());
        estado.tarjetaProperty().addListener((o, a, t) -> recalcular());
        chkNoProbado.selectedProperty().addListener((o, a, b) -> botones());
        chkSimular.selectedProperty().addListener((o, a, b) -> recalcular());
        cbGabineteReal.valueProperty().addListener((o, a, b) -> {
            if (!llenandoCombo) {
                recalcular();
            }
        });
        recalcular();
    }

    private void recalcular() {
        ResultadoPantalla r = estado.resultadoSeteoProperty().get();
        InfoTarjeta t = estado.tarjetaProperty().get();
        boxAvisos.getChildren().clear();
        boxNotas.getChildren().clear();
        if (r == null) {
            plan = null;
            lblPlan.setText("Escribe el rango de tu pantalla arriba.");
            lblResumenPlan.setText("");
            botones();
            return;
        }
        boolean simulable = t != null && t.totalReceptoras() == 1 && r.recorrido().size() > 1;
        boxSimulacion.setVisible(simulable);
        boxSimulacion.setManaged(simulable);
        if (simulable) {
            llenarGabinetes(r);
        } else {
            chkSimular.setSelected(false);
        }
        cbGabineteReal.setDisable(!chkSimular.isSelected());
        plan = simulable && chkSimular.isSelected()
                ? tarjetas.planificarSimulado(r, t, cbGabineteReal.getSelectionModel().getSelectedIndex())
                : tarjetas.planificar(r, t);
        lblPlan.setText(plan.describir());
        lblResumenPlan.setText(plan.resumen());
        lblEstadoSeteo.setText(t == null
                ? "Primero busca la tarjeta en «Conectar»."
                : "Tarjeta " + t.nombre() + " en " + t.puertoSerie() + ". Se guarda un respaldo antes de escribir y se comprueba releyendo.");
        // A la vista solo lo que impide setear (rojo). Las notas van en «Detalles».
        plan.errores().forEach(e -> boxAvisos.getChildren().add(ConexionTarjetaController.alerta(e, false)));
        plan.avisos().forEach(a -> boxNotas.getChildren().add(ConexionTarjetaController.aviso(a)));
        if (plan.sePuedeSetear() && plan.probado()) {
            boxNotas.getChildren().add(0, ConexionTarjetaController.alerta(
                    "Es la configuración probada: MCTRL300, una receptora de 128×128 en puerto 1 y origen 0,0.", true));
        }
        chkNoProbado.setVisible(!plan.probado());
        chkNoProbado.setManaged(!plan.probado());
        if (plan.probado()) {
            chkNoProbado.setSelected(false);
        }
        if (planAplicado != null && !aplicadoEsRespaldo && !planAplicado.puertos().equals(plan.puertos())) {
            planAplicado = null;      // el proyecto cambio: lo seteado ya no corresponde
        }
        botones();
    }

    private void llenarGabinetes(ResultadoPantalla r) {
        java.util.List<String> nombres = r.recorrido().stream().map(g -> g.etiqueta() + " · " + g.ubicacion()).toList();
        if (nombres.equals(cbGabineteReal.getItems())) {
            return;
        }
        llenandoCombo = true;
        int antes = cbGabineteReal.getSelectionModel().getSelectedIndex();
        cbGabineteReal.getItems().setAll(nombres);
        cbGabineteReal.getSelectionModel().select(antes >= 0 && antes < nombres.size() ? antes : 0);
        llenandoCombo = false;
    }

    private void botones() {
        boolean listo = plan != null && plan.sePuedeSetear() && (plan.probado() || chkNoProbado.isSelected());
        btnSetear.setDisable(ocupado || !listo);
        btnGuardarTarjeta.setDisable(ocupado || planAplicado == null);
        // Solo el paso que toca va en azul.
        btnSetear.getStyleClass().remove("accent");
        btnGuardarTarjeta.getStyleClass().remove("accent");
        (planAplicado != null ? btnGuardarTarjeta : btnSetear).getStyleClass().add("accent");
        btnRestaurar.setDisable(ocupado || estado.tarjetaProperty().get() == null);
        progresoSeteo.setVisible(ocupado);
        progresoSeteo.setManaged(ocupado);
    }

    @FXML
    void setear() {
        InfoTarjeta t = estado.tarjetaProperty().get();
        if (plan == null || t == null) {
            return;
        }
        PlanSeteo elegido = plan;
        String detalle = elegido.describir();
        String[] lineas = detalle.split("\n");
        if (lineas.length > 18) {
            detalle = String.join("\n", java.util.Arrays.copyOf(lineas, 16)) + "\n   … (" + (lineas.length - 16)
                    + " líneas más en la vista previa)";
        }
        String texto = "Se escribirá en " + t.nombre() + " (" + t.puertoSerie() + "):\n" + elegido.resumen() + "\n\n" + detalle
                + "\n\nAntes se guarda un respaldo en " + tarjetas.carpetaRespaldos()
                + ".\nNo se toca el brillo, ni el firmware, ni se hace reset de fábrica."
                + "\nTodavía NO se guarda en la tarjeta: si algo se ve mal, apágala o usa Restaurar respaldo."
                + (elegido.probado() ? "" : "\n\nATENCIÓN: configuración NO probada en hardware real.")
                + elegido.avisos().stream().filter(a -> a.startsWith("SIMULACIÓN")).map(a -> "\n\n" + a).findFirst().orElse("");
        LOG.info("[Interfaz] Botón Setear ahora pulsado; se muestra la confirmación");
        if (!notificador.confirmar("¿Setear la tarjeta?", texto)) {
            LOG.info("[Interfaz] Setear cancelado por el usuario: no se escribió nada");
            return;
        }
        LOG.info("[Interfaz] Setear confirmado por el usuario");
        boolean permitir = chkNoProbado.isSelected();
        ejecutar("Seteando…", log -> tarjetas.setear(t.puertoSerie(), elegido, false, permitir, log), r -> {
            if (r.correcto()) {
                planAplicado = elegido;
                aplicadoEsRespaldo = false;
                respaldoAplicado = r.respaldo();
                notificador.exito("Seteo aplicado. Mira la pantalla y, si está bien, pulsa Guardar en la tarjeta.");
            }
        });
    }

    @FXML
    void guardar() {
        InfoTarjeta t = estado.tarjetaProperty().get();
        if (planAplicado == null || t == null) {
            return;
        }
        LOG.info("[Interfaz] Botón Guardar en la tarjeta pulsado; se muestra la confirmación");
        if (!notificador.confirmar("¿Guardar en la tarjeta?",
                "Se guardará en la memoria de la emisora y de las receptoras, para que quede al apagar, esto:\n\n"
                        + planAplicado.describir() + "\n\n"
                        + "Guarda solo si ya viste en el LED que la imagen está bien.\n\n"
                        + "La emisora puede tardar en responder (se espera hasta 5 s). Si no confirma, NO se repite:"
                        + " la app te pedirá apagar y encender para comprobarlo.")) {
            LOG.info("[Interfaz] Guardar cancelado por el usuario: no se guardó nada");
            return;
        }
        LOG.info("[Interfaz] Guardar confirmado por el usuario");
        PlanSeteo p = planAplicado;
        ejecutar("Guardando…", log -> tarjetas.guardar(t.puertoSerie(), p, respaldoAplicado, log), r -> {
            if (r.correcto()) {
                planAplicado = null;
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
        LOG.info("[Interfaz] Botón Restaurar respaldo pulsado");
        File archivo = fc.showOpenDialog(lblPlan.getScene().getWindow());
        if (archivo == null || !notificador.confirmar("¿Restaurar respaldo?",
                "Se volverán a escribir las áreas de puerto, posiciones y cargas de " + archivo.getName()
                        + ". Antes se hace un respaldo del estado actual. No se guarda en la tarjeta hasta que pulses Guardar.")) {
            LOG.info("[Interfaz] Restaurar cancelado por el usuario: no se escribió nada");
            return;
        }
        LOG.info("[Interfaz] Restaurar confirmado por el usuario: {}", archivo.getName());
        ejecutar("Restaurando…", log -> tarjetas.restaurar(t.puertoSerie(), archivo.toPath(), false, log), r -> {
            if (r.correcto()) {
                planAplicado = TarjetaNovastarService.planDesde(RespaldoTarjeta.leer(archivo.toPath()));
                aplicadoEsRespaldo = true;
                respaldoAplicado = r.respaldo();
                notificador.info("Respaldo restaurado (todavía sin guardar). Si está bien, pulsa Guardar en la tarjeta.");
            }
        });
    }

    @org.springframework.beans.factory.annotation.Value("${logging.file.name:registros/led-setup.log}")
    private String archivoRegistro;

    @FXML
    void abrirRegistro() {
        Path carpeta = Path.of(archivoRegistro).toAbsolutePath().getParent();
        try {
            Files.createDirectories(carpeta);
            abridor.abrir(carpeta.toFile());
        } catch (Exception e) {
            notificador.error("No se pudo abrir " + carpeta + ": " + e.getMessage());
        }
    }

    @FXML
    void abrirRespaldos() {
        Path carpeta = tarjetas.carpetaRespaldos();
        try {
            Files.createDirectories(carpeta);
            abridor.abrir(carpeta.toFile());
        } catch (Exception e) {
            notificador.error("No se pudo abrir " + carpeta + ": " + e.getMessage());
        }
    }

    private void ejecutar(String titulo, Function<Consumer<String>, ResultadoSeteo> trabajo, Consumer<ResultadoSeteo> alTerminar) {
        ocupado = true;
        botones();
        txtRegistro.setVisible(true);
        txtRegistro.setManaged(true);
        txtRegistro.setText(titulo + "\n");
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
            botones();
        });
        tarea.setOnFailed(e -> {
            ocupado = false;
            String msg = tarea.getException().getMessage();
            LOG.warn("[Interfaz] {} falló: {}", titulo, msg);
            txtRegistro.appendText("✖ " + msg + "\n");
            notificador.error(msg);
            botones();
        });
        Thread hilo = new Thread(tarea, "tarjeta-novastar");
        hilo.setDaemon(true);
        hilo.start();
    }
}
