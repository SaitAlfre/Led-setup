package com.ejemplo.pantallasled.controller;

import com.ejemplo.pantallasled.model.SaDuJoErResultadoPantalla;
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
public class SaDuJoErSeteoTarjetaController {

    /** Lo que el usuario hizo en la interfaz queda en el registro, separado de lo que hizo el servicio. */
    private static final Logger LOG = LoggerFactory.getLogger(SaDuJoErSeteoTarjetaController.class);

    private final SaDuJoErTarjetaNovastarService tarjetas;
    private final SaDuJoErEstadoSesion estado;
    private final SaDuJoErNotificador notificador;
    private final SaDuJoErAbridorArchivos abridor;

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

    private SaDuJoErPlanSeteo plan;
    /** Plan que se seteo con exito y todavia no se guardo, con su respaldo. */
    private SaDuJoErPlanSeteo planAplicado;
    private Path respaldoAplicado;
    /** true si lo pendiente de guardar viene de "Restaurar respaldo" (no depende del proyecto abierto). */
    private boolean aplicadoEsRespaldo;
    private boolean ocupado;
    private boolean llenandoCombo;

    @FXML
    public void initialize() {
        estado.saDuJoErResultadoSeteoProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErR) -> saDuJoErRecalcular());
        estado.saDuJoErTarjetaProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErT) -> saDuJoErRecalcular());
        chkNoProbado.selectedProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErB) -> saDuJoErBotones());
        chkSimular.selectedProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErB) -> saDuJoErRecalcular());
        cbGabineteReal.valueProperty().addListener((saDuJoErO, saDuJoErA, saDuJoErB) -> {
            if (!llenandoCombo) {
                saDuJoErRecalcular();
            }
        });
        saDuJoErRecalcular();
    }

    private void saDuJoErRecalcular() {
        SaDuJoErResultadoPantalla saDuJoErR = estado.saDuJoErResultadoSeteoProperty().get();
        SaDuJoErInfoTarjeta saDuJoErT = estado.saDuJoErTarjetaProperty().get();
        boxAvisos.getChildren().clear();
        boxNotas.getChildren().clear();
        if (saDuJoErR == null) {
            plan = null;
            lblPlan.setText("Escribe el rango de tu pantalla arriba.");
            lblResumenPlan.setText("");
            saDuJoErBotones();
            return;
        }
        boolean saDuJoErSimulable = saDuJoErT != null && saDuJoErT.saDuJoErTotalReceptoras() == 1 && saDuJoErR.recorrido().size() > 1;
        boxSimulacion.setVisible(saDuJoErSimulable);
        boxSimulacion.setManaged(saDuJoErSimulable);
        if (saDuJoErSimulable) {
            saDuJoErLlenarGabinetes(saDuJoErR);
        } else {
            chkSimular.setSelected(false);
        }
        cbGabineteReal.setDisable(!chkSimular.isSelected());
        plan = saDuJoErSimulable && chkSimular.isSelected()
                ? tarjetas.saDuJoErPlanificarSimulado(saDuJoErR, saDuJoErT, cbGabineteReal.getSelectionModel().getSelectedIndex())
                : tarjetas.saDuJoErPlanificar(saDuJoErR, saDuJoErT);
        lblPlan.setText(plan.saDuJoErDescribir());
        lblResumenPlan.setText(plan.saDuJoErResumen());
        lblEstadoSeteo.setText(saDuJoErT == null
                ? "Primero busca la tarjeta en «Conectar»."
                : "Tarjeta " + saDuJoErT.nombre() + " en " + saDuJoErT.puertoSerie() + ". Se guarda un respaldo antes de escribir y se comprueba releyendo.");
        // A la vista solo lo que impide setear (rojo). Las notas van en «Detalles».
        plan.errores().forEach(saDuJoErE -> boxAvisos.getChildren().add(SaDuJoErConexionTarjetaController.saDuJoErAlerta(saDuJoErE, false)));
        plan.avisos().forEach(saDuJoErA -> boxNotas.getChildren().add(SaDuJoErConexionTarjetaController.saDuJoErAviso(saDuJoErA)));
        if (plan.saDuJoErSePuedeSetear() && plan.probado()) {
            boxNotas.getChildren().add(0, SaDuJoErConexionTarjetaController.saDuJoErAlerta(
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
        saDuJoErBotones();
    }

    private void saDuJoErLlenarGabinetes(SaDuJoErResultadoPantalla saDuJoErR) {
        java.util.List<String> saDuJoErNombres = saDuJoErR.recorrido().stream().map(saDuJoErG -> saDuJoErG.saDuJoErEtiqueta() + " · " + saDuJoErG.saDuJoErUbicacion()).toList();
        if (saDuJoErNombres.equals(cbGabineteReal.getItems())) {
            return;
        }
        llenandoCombo = true;
        int saDuJoErAntes = cbGabineteReal.getSelectionModel().getSelectedIndex();
        cbGabineteReal.getItems().setAll(saDuJoErNombres);
        cbGabineteReal.getSelectionModel().select(saDuJoErAntes >= 0 && saDuJoErAntes < saDuJoErNombres.size() ? saDuJoErAntes : 0);
        llenandoCombo = false;
    }

    private void saDuJoErBotones() {
        boolean saDuJoErListo = plan != null && plan.saDuJoErSePuedeSetear() && (plan.probado() || chkNoProbado.isSelected());
        btnSetear.setDisable(ocupado || !saDuJoErListo);
        btnGuardarTarjeta.setDisable(ocupado || planAplicado == null);
        // Solo el paso que toca va en azul.
        btnSetear.getStyleClass().remove("accent");
        btnGuardarTarjeta.getStyleClass().remove("accent");
        (planAplicado != null ? btnGuardarTarjeta : btnSetear).getStyleClass().add("accent");
        btnRestaurar.setDisable(ocupado || estado.saDuJoErTarjetaProperty().get() == null);
        progresoSeteo.setVisible(ocupado);
        progresoSeteo.setManaged(ocupado);
    }

    @FXML
    void saDuJoErSetear() {
        SaDuJoErInfoTarjeta saDuJoErT = estado.saDuJoErTarjetaProperty().get();
        if (plan == null || saDuJoErT == null) {
            return;
        }
        SaDuJoErPlanSeteo saDuJoErElegido = plan;
        String saDuJoErDetalle = saDuJoErElegido.saDuJoErDescribir();
        String[] saDuJoErLineas = saDuJoErDetalle.split("\n");
        if (saDuJoErLineas.length > 18) {
            saDuJoErDetalle = String.join("\n", java.util.Arrays.copyOf(saDuJoErLineas, 16)) + "\n   … (" + (saDuJoErLineas.length - 16)
                    + " líneas más en la vista previa)";
        }
        String saDuJoErTexto = "Se escribirá en " + saDuJoErT.nombre() + " (" + saDuJoErT.puertoSerie() + "):\n" + saDuJoErElegido.saDuJoErResumen() + "\n\n" + saDuJoErDetalle
                + "\n\nAntes se guarda un respaldo en " + tarjetas.saDuJoErCarpetaRespaldos()
                + ".\nNo se toca el brillo, ni el firmware, ni se hace reset de fábrica."
                + "\nTodavía NO se guarda en la tarjeta: si algo se ve mal, apágala o usa Restaurar respaldo."
                + (saDuJoErElegido.probado() ? "" : "\n\nATENCIÓN: configuración NO probada en hardware real.")
                + saDuJoErElegido.avisos().stream().filter(saDuJoErA -> saDuJoErA.startsWith("SIMULACIÓN")).map(saDuJoErA -> "\n\n" + saDuJoErA).findFirst().orElse("");
        LOG.info("[Interfaz] Botón Setear ahora pulsado; se muestra la confirmación");
        if (!notificador.saDuJoErConfirmar("¿Setear la tarjeta?", saDuJoErTexto)) {
            LOG.info("[Interfaz] Setear cancelado por el usuario: no se escribió nada");
            return;
        }
        LOG.info("[Interfaz] Setear confirmado por el usuario");
        boolean saDuJoErPermitir = chkNoProbado.isSelected();
        saDuJoErEjecutar("Seteando…", saDuJoErLog -> tarjetas.saDuJoErSetear(saDuJoErT.puertoSerie(), saDuJoErElegido, false, saDuJoErPermitir, saDuJoErLog), saDuJoErR -> {
            if (saDuJoErR.correcto()) {
                planAplicado = saDuJoErElegido;
                aplicadoEsRespaldo = false;
                respaldoAplicado = saDuJoErR.respaldo();
                notificador.saDuJoErExito("Seteo aplicado. Mira la pantalla y, si está bien, pulsa Guardar en la tarjeta.");
            }
        });
    }

    @FXML
    void saDuJoErGuardar() {
        SaDuJoErInfoTarjeta saDuJoErT = estado.saDuJoErTarjetaProperty().get();
        if (planAplicado == null || saDuJoErT == null) {
            return;
        }
        LOG.info("[Interfaz] Botón Guardar en la tarjeta pulsado; se muestra la confirmación");
        if (!notificador.saDuJoErConfirmar("¿Guardar en la tarjeta?",
                "Se guardará en la memoria de la emisora y de las receptoras, para que quede al apagar, esto:\n\n"
                        + planAplicado.saDuJoErDescribir() + "\n\n"
                        + "Guarda solo si ya viste en el LED que la imagen está bien.\n\n"
                        + "La emisora puede tardar en responder (se espera hasta 5 s). Si no confirma, NO se repite:"
                        + " la app te pedirá apagar y encender para comprobarlo.")) {
            LOG.info("[Interfaz] Guardar cancelado por el usuario: no se guardó nada");
            return;
        }
        LOG.info("[Interfaz] Guardar confirmado por el usuario");
        SaDuJoErPlanSeteo saDuJoErP = planAplicado;
        saDuJoErEjecutar("Guardando…", saDuJoErLog -> tarjetas.saDuJoErGuardar(saDuJoErT.puertoSerie(), saDuJoErP, respaldoAplicado, saDuJoErLog), saDuJoErR -> {
            if (saDuJoErR.correcto()) {
                planAplicado = null;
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
        LOG.info("[Interfaz] Botón Restaurar respaldo pulsado");
        File saDuJoErArchivo = saDuJoErFc.showOpenDialog(lblPlan.getScene().getWindow());
        if (saDuJoErArchivo == null || !notificador.saDuJoErConfirmar("¿Restaurar respaldo?",
                "Se volverán a escribir las áreas de puerto, posiciones y cargas de " + saDuJoErArchivo.getName()
                        + ". Antes se hace un respaldo del estado actual. No se guarda en la tarjeta hasta que pulses Guardar.")) {
            LOG.info("[Interfaz] Restaurar cancelado por el usuario: no se escribió nada");
            return;
        }
        LOG.info("[Interfaz] Restaurar confirmado por el usuario: {}", saDuJoErArchivo.getName());
        saDuJoErEjecutar("Restaurando…", saDuJoErLog -> tarjetas.saDuJoErRestaurar(saDuJoErT.puertoSerie(), saDuJoErArchivo.toPath(), false, saDuJoErLog), saDuJoErR -> {
            if (saDuJoErR.correcto()) {
                planAplicado = SaDuJoErTarjetaNovastarService.saDuJoErPlanDesde(SaDuJoErRespaldoTarjeta.saDuJoErLeer(saDuJoErArchivo.toPath()));
                aplicadoEsRespaldo = true;
                respaldoAplicado = saDuJoErR.respaldo();
                notificador.saDuJoErInfo("Respaldo restaurado (todavía sin guardar). Si está bien, pulsa Guardar en la tarjeta.");
            }
        });
    }

    @org.springframework.beans.factory.annotation.Value("${logging.file.name:registros/led-setup.log}")
    private String archivoRegistro;

    @FXML
    void saDuJoErAbrirRegistro() {
        Path saDuJoErCarpeta = Path.of(archivoRegistro).toAbsolutePath().getParent();
        try {
            Files.createDirectories(saDuJoErCarpeta);
            abridor.saDuJoErAbrir(saDuJoErCarpeta.toFile());
        } catch (Exception saDuJoErE) {
            notificador.saDuJoErError("No se pudo abrir " + saDuJoErCarpeta + ": " + saDuJoErE.getMessage());
        }
    }

    @FXML
    void saDuJoErAbrirRespaldos() {
        Path saDuJoErCarpeta = tarjetas.saDuJoErCarpetaRespaldos();
        try {
            Files.createDirectories(saDuJoErCarpeta);
            abridor.saDuJoErAbrir(saDuJoErCarpeta.toFile());
        } catch (Exception saDuJoErE) {
            notificador.saDuJoErError("No se pudo abrir " + saDuJoErCarpeta + ": " + saDuJoErE.getMessage());
        }
    }

    private void saDuJoErEjecutar(String saDuJoErTitulo, Function<Consumer<String>, SaDuJoErResultadoSeteo> saDuJoErTrabajo, Consumer<SaDuJoErResultadoSeteo> saDuJoErAlTerminar) {
        ocupado = true;
        saDuJoErBotones();
        txtRegistro.setVisible(true);
        txtRegistro.setManaged(true);
        txtRegistro.setText(saDuJoErTitulo + "\n");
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
            saDuJoErBotones();
        });
        saDuJoErTarea.setOnFailed(saDuJoErE -> {
            ocupado = false;
            String saDuJoErMsg = saDuJoErTarea.getException().getMessage();
            LOG.warn("[Interfaz] {} falló: {}", saDuJoErTitulo, saDuJoErMsg);
            txtRegistro.appendText("✖ " + saDuJoErMsg + "\n");
            notificador.saDuJoErError(saDuJoErMsg);
            saDuJoErBotones();
        });
        Thread saDuJoErHilo = new Thread(saDuJoErTarea, "tarjeta-novastar");
        saDuJoErHilo.setDaemon(true);
        saDuJoErHilo.start();
    }
}
